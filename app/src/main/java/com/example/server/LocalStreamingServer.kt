package com.example.server

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.example.R
import com.example.data.db.*
import com.example.data.model.ServerRuntimeStatus
import com.example.data.repository.AbotalalRepository
import com.example.media.LocalStorageManager
import com.example.network.NetworkInfoProvider
import com.example.notifications.AppNotificationHelper
import com.example.security.SecurityManager
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.plugins.autohead.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.utils.io.*
import io.ktor.websocket.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.RandomAccessFile
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Duration.Companion.seconds

class LocalStreamingServer(
    private val context: Context,
    private val repository: AbotalalRepository,
    private val storageManager: LocalStorageManager,
    private val securityManager: SecurityManager,
    private val networkInfoProvider: NetworkInfoProvider,
    private val screenBroadcastManager: ScreenBroadcastManager? = null
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val lifecycleMutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverEngine: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null
    private var monitorJob: Job? = null
    private var udpDiscoveryJob: Job? = null
    private var udpSocket: DatagramSocket? = null
    private var nsdManager: NsdManager? = null
    private var nsdRegListener: NsdManager.RegistrationListener? = null

    private val activeSockets = ConcurrentHashMap<Long, MutableSet<DefaultWebSocketServerSession>>()
    private val bytesInCurrentWindow = AtomicLong(0L)
    private val totalBytesServedSession = AtomicLong(0L)

    private val _status = MutableStateFlow(ServerRuntimeStatus())
    val status: StateFlow<ServerRuntimeStatus> = _status.asStateFlow()

    suspend fun start(requestedPort: Int? = null): Result<ServerRuntimeStatus> = lifecycleMutex.withLock {
        val existing = serverEngine
        if (existing != null && _status.value.isRunning) {
            return@withLock Result.success(_status.value)
        }

        val settings = repository.getServerSettingsSnapshot()
        val rawPort = requestedPort ?: settings.httpPort
        val port = if (rawPort == 80) 80 else rawPort.coerceIn(1024, 65535)
        val net = networkInfoProvider.getNetworkStatus()
        val effectiveHost = settings.customHostIp.trim().ifBlank { net.localIpv4 }
        val effectiveUrl = buildLoungeUrl(effectiveHost, port, settings.customLoungeAlias, settings.includePortInUrl)

        _status.value = _status.value.copy(
            isStarting = true,
            lastError = null,
            port = port,
            localIp = effectiveHost,
            loungeUrl = effectiveUrl,
            wifiConnected = net.isWifiOrHotspotUp,
            networkName = net.transportLabel
        )

        return@withLock runCatching {
            val engine = embeddedServer(CIO, port = port, host = "0.0.0.0") {
                configureApplication()
            }
            engine.start(wait = false)
            serverEngine = engine
            totalBytesServedSession.set(0L)
            bytesInCurrentWindow.set(0L)

            val newStatus = ServerRuntimeStatus(
                isRunning = true,
                isStarting = false,
                localIp = effectiveHost,
                port = port,
                loungeUrl = effectiveUrl,
                wifiConnected = net.isWifiOrHotspotUp,
                networkName = net.transportLabel,
                startedAtMillis = System.currentTimeMillis()
            )
            _status.value = newStatus
            startTelemetryMonitor()
            startDiscoveryResponders(port)
            repository.logActivity("تشغيل خادم البث", "يعمل الخادم على ${newStatus.loungeUrl}")
            newStatus
        }.onFailure { err ->
            serverEngine = null
            val friendlyMsg = if (port < 1024) {
                "نظام Android يمنع الربط المباشر على المنفذ $port بدون صلاحيات Root. استخدم المنفذ 8080 مع تفعيل تحويل NAT (80 -> 8080) في MikroTik للوصول بدون بورت."
            } else {
                err.localizedMessage ?: "تعذر تشغيل الخادم على المنفذ $port"
            }
            _status.value = _status.value.copy(
                isRunning = false,
                isStarting = false,
                lastError = friendlyMsg
            )
            repository.logActivity("خطأ تشغيل الخادم", friendlyMsg, level = "ERROR")
        }
    }

    suspend fun stop(): ServerRuntimeStatus = lifecycleMutex.withLock {
        stopDiscoveryResponders()
        monitorJob?.cancel()
        monitorJob = null
        activeSockets.values.flatten().forEach { ws ->
            runCatching { ws.close(CloseReason(CloseReason.Codes.GOING_AWAY, "Server stopped")) }
        }
        activeSockets.clear()
        runCatching { serverEngine?.stop(300, 1000) }
        serverEngine = null
        val net = networkInfoProvider.getNetworkStatus()
        val cfg = repository.getServerSettingsSnapshot()
        val effectiveHost = cfg.customHostIp.trim().ifBlank { net.localIpv4 }
        val effectiveUrl = buildLoungeUrl(effectiveHost, _status.value.port, cfg.customLoungeAlias, cfg.includePortInUrl)
        val stopped = ServerRuntimeStatus(
            isRunning = false,
            isStarting = false,
            localIp = effectiveHost,
            port = _status.value.port,
            loungeUrl = effectiveUrl,
            wifiConnected = net.isWifiOrHotspotUp,
            networkName = net.transportLabel
        )
        _status.value = stopped
        repository.logActivity("إيقاف خادم البث", "تم إيقاف الخادم محلياً")
        stopped
    }

    suspend fun restart(port: Int? = null): Result<ServerRuntimeStatus> {
        stop()
        delay(250)
        return start(port)
    }

    private fun startTelemetryMonitor() {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val speed = bytesInCurrentWindow.getAndSet(0L)
                val net = networkInfoProvider.getNetworkStatus()
                val cfg = repository.getServerSettingsSnapshot()
                val port = _status.value.port
                val effectiveHost = cfg.customHostIp.trim().ifBlank { net.localIpv4 }
                _status.value = _status.value.copy(
                    localIp = effectiveHost,
                    loungeUrl = buildLoungeUrl(effectiveHost, port, cfg.customLoungeAlias, cfg.includePortInUrl),
                    wifiConnected = net.isWifiOrHotspotUp,
                    networkName = net.transportLabel,
                    transferSpeedBytesPerSec = speed,
                    totalBytesServedSession = totalBytesServedSession.get()
                )
                repository.expireStaleSessions(150_000L)
            }
        }
    }

    fun buildLoungeUrl(hostIp: String, port: Int, alias: String, includePort: Boolean = true): String {
        val cleanAlias = alias.trim()
        val showPort = includePort && port != 80
        return when {
            cleanAlias.startsWith("http://", ignoreCase = true) || cleanAlias.startsWith("https://", ignoreCase = true) -> cleanAlias
            cleanAlias.isNotBlank() -> if (showPort) "http://$cleanAlias:$port" else "http://$cleanAlias"
            else -> if (showPort) "http://$hostIp:$port" else "http://$hostIp"
        }
    }

    suspend fun broadcastChatMessage(message: MessageEntity) {
        val envelope = json.encodeToString(
            WsEnvelope(type = "chat_message", payloadJson = json.encodeToString(message))
        )
        if (message.isBroadcast || message.recipientViewerId == null) {
            if (message.isBroadcast) {
                sendToAllSockets(envelope)
            } else {
                sendToViewerSockets(message.viewerId, envelope)
            }
        } else {
            sendToViewerSockets(message.recipientViewerId, envelope)
        }
    }

    suspend fun pushNotificationToClients(notification: NotificationEntity) {
        val envelope = json.encodeToString(
            WsEnvelope(type = "notification_push", payloadJson = json.encodeToString(notification))
        )
        val targetId = notification.targetViewerId
        if (targetId != null && targetId > 0) {
            sendToViewerSockets(targetId, envelope)
        } else {
            sendToAllSockets(envelope)
        }
    }

    suspend fun pushThemeUpdateToClients() {
        val identity = repository.getIdentitySnapshot()
        val occasion = repository.getOccasionSnapshot()
        val sliderCfg = repository.getHeroSliderConfigSnapshot()
        val heroSlides = repository.getHeroSlidesSnapshot().filter { it.isActive }.sortedBy { it.sortOrder }
        val epDisplay = repository.getEpisodeDisplaySnapshot()
        val iconCfg = repository.getIconConfigSnapshot()
        val fallbacks = repository.getFallbackImagesSnapshot()
        val studioOverlay = repository.getLiveStudioOverlaySnapshot()
        val viewerControl = repository.getViewerAppControlSnapshot()
        val payload = json.encodeToString(mapOf(
            "identity" to json.encodeToString(identity),
            "occasion" to json.encodeToString(occasion),
            "sliderConfig" to json.encodeToString(sliderCfg),
            "heroSlides" to json.encodeToString(heroSlides),
            "episodeDisplay" to json.encodeToString(epDisplay),
            "iconConfig" to json.encodeToString(iconCfg),
            "fallbackImages" to json.encodeToString(fallbacks),
            "studioOverlay" to json.encodeToString(studioOverlay),
            "viewerControl" to json.encodeToString(viewerControl)
        ))
        sendToAllSockets(json.encodeToString(WsEnvelope(type = "theme_updated", payloadJson = payload)))
    }

    suspend fun pushStudioOverlayUpdate() {
        val studioOverlay = repository.getLiveStudioOverlaySnapshot()
        sendToAllSockets(
            json.encodeToString(
                WsEnvelope(type = "studio_overlay_updated", payloadJson = json.encodeToString(studioOverlay))
            )
        )
    }

    suspend fun pushViewerControlUpdate() {
        val viewerControl = repository.getViewerAppControlSnapshot()
        sendToAllSockets(
            json.encodeToString(
                WsEnvelope(type = "viewer_control_updated", payloadJson = json.encodeToString(viewerControl))
            )
        )
    }

    suspend fun pushViewerAccountUpdate(viewer: ViewerEntity) {
        val summary = toViewerSummary(viewer, System.currentTimeMillis())
        val envelope = json.encodeToString(
            WsEnvelope(type = "account_updated", payloadJson = json.encodeToString(summary))
        )
        sendToViewerSockets(viewer.id, envelope)
    }

    suspend fun disconnectViewer(viewerId: Long, reason: String) {
        val envelope = json.encodeToString(WsEnvelope(type = "force_disconnect", payloadJson = reason))
        sendToViewerSockets(viewerId, envelope)
        activeSockets.remove(viewerId)?.forEach { ws ->
            runCatching { ws.close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, reason)) }
        }
    }

    private fun startDiscoveryResponders(port: Int) {
        stopDiscoveryResponders()
        // 1. Android NSD (mDNS) registration
        runCatching {
            val mgr = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return@runCatching
            val info = NsdServiceInfo().apply {
                serviceName = "ABOTALAL-TV"
                serviceType = "_abotalaltv._tcp."
                setPort(port)
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(nsdServiceInfo: NsdServiceInfo) {}
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                override fun onServiceUnregistered(arg0: NsdServiceInfo) {}
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
            }
            mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
            nsdManager = mgr
            nsdRegListener = listener
        }
        // 2. UDP LAN Broadcast Discovery Responder (port 48910)
        udpDiscoveryJob = scope.launch {
            runCatching {
                val sock = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    bind(InetSocketAddress(48910))
                }
                udpSocket = sock
                val buf = ByteArray(512)
                while (isActive && !sock.isClosed) {
                    val pkt = DatagramPacket(buf, buf.size)
                    sock.receive(pkt)
                    val msg = String(pkt.data, 0, pkt.length, Charsets.UTF_8).trim()
                    if (msg.startsWith("ABOTALAL_DISCOVER")) {
                        val identity = repository.getIdentitySnapshot()
                        val st = _status.value
                        val reply = "ABOTALAL_FOUND|${st.loungeUrl}|${identity.loungeName.replace("|", " ")}|${st.port}"
                        val outBytes = reply.toByteArray(Charsets.UTF_8)
                        val replyPkt = DatagramPacket(outBytes, outBytes.size, pkt.address, pkt.port)
                        runCatching { sock.send(replyPkt) }
                    }
                }
            }
        }
    }

    private fun stopDiscoveryResponders() {
        runCatching {
            val mgr = nsdManager
            val listener = nsdRegListener
            if (mgr != null && listener != null) mgr.unregisterService(listener)
        }
        nsdRegListener = null
        nsdManager = null
        runCatching { udpSocket?.close() }
        udpSocket = null
        udpDiscoveryJob?.cancel()
        udpDiscoveryJob = null
    }

    private suspend fun sendToViewerSockets(viewerId: Long, text: String) {
        val set = activeSockets[viewerId] ?: return
        val dead = mutableListOf<DefaultWebSocketServerSession>()
        for (ws in set) {
            val res = runCatching { ws.send(Frame.Text(text)) }
            if (res.isFailure) dead.add(ws)
        }
        set.removeAll(dead.toSet())
    }

    private suspend fun sendToAllSockets(text: String) {
        for (key in activeSockets.keys) {
            sendToViewerSockets(key, text)
        }
    }

    private fun Application.configureApplication() {
        install(AutoHeadResponse)
        install(ContentNegotiation) {
            json(this@LocalStreamingServer.json)
        }
        install(CORS) {
            anyHost()
            allowHeader(HttpHeaders.ContentType)
            allowHeader(HttpHeaders.Range)
            allowHeader("X-Session-Token")
            exposeHeader(HttpHeaders.ContentRange)
            exposeHeader(HttpHeaders.AcceptRanges)
            allowMethod(HttpMethod.Get)
            allowMethod(HttpMethod.Post)
            allowMethod(HttpMethod.Head)
            allowMethod(HttpMethod.Options)
        }
        install(WebSockets) {
            pingPeriod = 20.seconds
            timeout = 30.seconds
            maxFrameSize = 1024L * 1024L
            masking = false
        }

        routing {
            // Static Responsive Web Lounge UI
            get("/") { serveWebAsset(call, "web/index.html", ContentType.Text.Html.withCharset(Charsets.UTF_8)) }
            get("/index.html") { serveWebAsset(call, "web/index.html", ContentType.Text.Html.withCharset(Charsets.UTF_8)) }
            get("/styles.css") { serveWebAsset(call, "web/styles.css", ContentType.Text.CSS.withCharset(Charsets.UTF_8)) }
            get("/app.js") { serveWebAsset(call, "web/app.js", ContentType.Application.JavaScript.withCharset(Charsets.UTF_8)) }
            get("/fonts/{fileName}") {
                val fn = call.parameters["fileName"]?.replace("..", "")?.replace("/", "") ?: ""
                if (fn.endsWith(".ttf")) {
                    runCatching {
                        serveWebAsset(call, "web/fonts/$fn", ContentType.parse("font/ttf"))
                    }.onFailure { call.respond(HttpStatusCode.NotFound) }
                } else {
                    call.respond(HttpStatusCode.NotFound)
                }
            }

            // Built-in default visual assets for web lounge fallback
            get("/assets/hero-default.jpg") { serveRawDrawable(call, R.drawable.img_hero_lounge, ContentType.Image.JPEG) }
            get("/assets/ramadan-default.jpg") { serveRawDrawable(call, R.drawable.img_ramadan_decor, ContentType.Image.JPEG) }
            get("/assets/logo-default.jpg") { serveRawDrawable(call, R.drawable.ic_abotalal_logo, ContentType.Image.JPEG) }

            // Lightweight Auto-Discovery Ping Endpoint
            get("/api/v1/ping") {
                val identity = repository.getIdentitySnapshot()
                val st = _status.value
                call.respond(
                    ServerPingResponse(
                        app = "ABOTALAL_TV",
                        loungeName = identity.loungeName,
                        subtitle = identity.subtitle,
                        ip = st.localIp,
                        port = st.port,
                        loungeUrl = st.loungeUrl
                    )
                )
            }

            // Viewer Bootstrap & Session Registration
            get("/api/v1/bootstrap") {
                val remoteIp = call.request.local.remoteAddress
                val userAgent = call.request.headers[HttpHeaders.UserAgent].orEmpty()
                val reqToken = call.request.queryParameters["token"]
                    ?: call.request.headers["X-Session-Token"]
                    ?: ""

                val viewer = resolveOrRegisterViewer(reqToken, remoteIp, userAgent)
                val identity = repository.getIdentitySnapshot()
                val rawOccasion = repository.getOccasionSnapshot()
                val now = System.currentTimeMillis()
                val occasionInWindow = rawOccasion.enabled &&
                    (rawOccasion.startDateMillis == 0L || now >= rawOccasion.startDateMillis) &&
                    (rawOccasion.endDateMillis == 0L || now <= rawOccasion.endDateMillis)
                val effectiveOccasion = rawOccasion.copy(enabled = occasionInWindow)
                val serverCfg = repository.getServerSettingsSnapshot()
                val policy = repository.getViewingPolicySnapshot()
                val banners = repository.getAllPostersSnapshot().filter { it.isActive }.sortedBy { it.sortOrder }
                val heroSlides = repository.getHeroSlidesSnapshot().filter { it.isActive }.sortedBy { it.sortOrder }
                val sliderConfig = repository.getHeroSliderConfigSnapshot()
                val episodeDisplay = repository.getEpisodeDisplaySnapshot()
                val iconConfig = repository.getIconConfigSnapshot()
                val fallbackImages = repository.getFallbackImagesSnapshot()
                val studioOverlay = repository.getLiveStudioOverlaySnapshot()
                val viewerControl = repository.getViewerAppControlSnapshot()
                val categories = repository.getCategoriesSnapshot().filter { it.isVisible && it.isEnabled }.sortedBy { it.sortOrder }
                val activeNotifs = repository.getAllNotificationsSnapshot().filter {
                    it.isActive &&
                        (it.scheduledAt == 0L || it.scheduledAt <= now) &&
                        (it.expiresAt == 0L || it.expiresAt >= now) &&
                        (it.targetViewerId == null || it.targetViewerId == viewer.id)
                }

                call.respond(
                    BootstrapResponse(
                        viewer = toViewerSummary(viewer, now),
                        identity = identity,
                        occasion = effectiveOccasion,
                        chatEnabled = serverCfg.chatEnabled,
                        notificationsEnabled = serverCfg.notificationsEnabled,
                        policyMode = policy.mode,
                        banners = banners,
                        heroSlides = heroSlides,
                        sliderConfig = sliderConfig,
                        episodeDisplay = episodeDisplay,
                        iconConfig = iconConfig,
                        fallbackImages = fallbackImages,
                        studioOverlay = studioOverlay,
                        viewerControl = viewerControl,
                        downloadsGlobalEnabled = serverCfg.downloadsGlobalEnabled,
                        downloadsDefaultMode = serverCfg.downloadsDefaultMode,
                        categories = categories,
                        activeNotifications = activeNotifs
                    )
                )
            }

            // Full Catalog
            get("/api/v1/catalog") {
                val token = call.request.queryParameters["token"] ?: call.request.headers["X-Session-Token"] ?: ""
                val viewer = if (token.isNotBlank()) repository.getViewerByToken(token) else null
                if (viewer?.isBlocked == true) {
                    call.respond(HttpStatusCode.Forbidden, mapOf("error" to "تم حظر هذا الجهاز"))
                    return@get
                }
                val serverCfg = repository.getServerSettingsSnapshot()
                val categories = repository.getCategoriesSnapshot().filter { it.isVisible && it.isEnabled }.sortedBy { it.sortOrder }
                val allSeries = repository.getAllSeriesSnapshot().filter { it.isVisible }
                val seriesMap = allSeries.associateBy { it.id }
                val recentEps = if (serverCfg.newEpisodesSectionEnabled) {
                    repository.getRecentEpisodesSnapshot(serverCfg.newEpisodesMaxCount.coerceIn(4, 50))
                        .mapNotNull { ep ->
                            val s = seriesMap[ep.seriesId] ?: return@mapNotNull null
                            RecentEpisodeDto(
                                episode = ep,
                                seriesTitle = s.title,
                                seriesPosterPath = s.posterPath,
                                seriesSubCategory = s.subCategory,
                                translationType = s.translationType
                            )
                        }
                } else emptyList()

                call.respond(
                    CatalogResponse(
                        categories = categories,
                        series = allSeries,
                        recentEpisodes = recentEps,
                        latestSeries = allSeries.maxByOrNull { it.createdAt },
                        newEpisodesEnabled = serverCfg.newEpisodesSectionEnabled,
                        movies = repository.getAllMoviesSnapshot().filter { it.isVisible },
                        programs = repository.getAllProgramsSnapshot().filter { it.isVisible },
                        liveChannels = repository.getAllLiveChannelsSnapshot().filter { it.isActive },
                        audioFiles = repository.getAllAudioSnapshot().filter { it.isVisible },
                        books = repository.getAllBooksSnapshot().filter { it.isVisible },
                        androidApps = repository.getAllAndroidAppsSnapshot().filter { it.isVisible },
                        favorites = viewer?.let { repository.getFavoritesForViewer(it.id) }.orEmpty(),
                        watchHistory = viewer?.let { repository.getWatchHistoryForViewer(it.id) }.orEmpty()
                    )
                )
            }

            // Advanced Multi-Criteria Search
            get("/api/v1/search") {
                val q = call.request.queryParameters["q"]?.trim().orEmpty()
                val sectionType = call.request.queryParameters["sectionType"]?.trim().orEmpty()
                val subCategory = call.request.queryParameters["subCategory"]?.trim().orEmpty()
                val translationType = call.request.queryParameters["translationType"]?.trim().orEmpty()
                val year = call.request.queryParameters["year"]?.toIntOrNull()
                val onlyNew = call.request.queryParameters["isNew"] == "true"
                val access = call.request.queryParameters["accessType"]?.trim().orEmpty()

                val visibleCats = repository.getCategoriesSnapshot().filter { it.isVisible && it.isEnabled }.map { it.id }.toSet()
                val allSeries = repository.getAllSeriesSnapshot().filter { it.isVisible && it.categoryId in visibleCats }
                val seriesMap = allSeries.associateBy { it.id }

                val matchedSeries = if (sectionType.isBlank() || sectionType == "SERIES") {
                    allSeries.filter { s ->
                        (q.isBlank() || s.title.contains(q, true) || s.description.contains(q, true) || s.genre.contains(q, true) || s.authors.contains(q, true)) &&
                            (subCategory.isBlank() || s.subCategory == subCategory || s.subCategory.contains(subCategory, true)) &&
                            (translationType.isBlank() || s.translationType == translationType) &&
                            (year == null || s.releaseYear == year) &&
                            (!onlyNew || s.isNew) &&
                            (access.isBlank() || s.accessType == access)
                    }
                } else emptyList()

                val matchedMovies = if (sectionType.isBlank() || sectionType == "MOVIES") {
                    repository.getAllMoviesSnapshot().filter { m ->
                        m.isVisible && m.categoryId in visibleCats &&
                            (q.isBlank() || m.title.contains(q, true) || m.description.contains(q, true) || m.genre.contains(q, true)) &&
                            (subCategory.isBlank() || m.subCategory == subCategory || m.subCategory.contains(subCategory, true)) &&
                            (translationType.isBlank() || m.translationType == translationType) &&
                            (year == null || m.releaseYear == year) &&
                            (!onlyNew || m.isNew) &&
                            (access.isBlank() || m.accessType == access)
                    }
                } else emptyList()

                val matchedEpisodes = if (sectionType.isBlank() || sectionType == "EPISODES") {
                    repository.getRecentEpisodesSnapshot(60).mapNotNull { ep ->
                        val s = seriesMap[ep.seriesId] ?: return@mapNotNull null
                        val hit = (q.isBlank() || ep.title.contains(q, true) || s.title.contains(q, true)) &&
                            (subCategory.isBlank() || s.subCategory == subCategory) &&
                            (translationType.isBlank() || s.translationType == translationType) &&
                            (access.isBlank() || ep.accessType == access)
                        if (hit) RecentEpisodeDto(ep, s.title, s.posterPath, s.subCategory, s.translationType) else null
                    }
                } else emptyList()

                val matchedPrograms = if (sectionType.isBlank() || sectionType == "PROGRAMS") {
                    repository.getAllProgramsSnapshot().filter { p ->
                        p.isVisible && p.categoryId in visibleCats &&
                            (q.isBlank() || p.title.contains(q, true) || p.description.contains(q, true)) &&
                            (year == null || p.releaseYear == year) &&
                            (access.isBlank() || p.accessType == access)
                    }
                } else emptyList()

                val matchedLive = if (sectionType.isBlank() || sectionType == "LIVE") {
                    repository.getAllLiveChannelsSnapshot().filter { ch ->
                        ch.isActive && ch.categoryId in visibleCats &&
                            (q.isBlank() || ch.name.contains(q, true) || ch.description.contains(q, true) || ch.categoryGroup.contains(q, true)) &&
                            (access.isBlank() || ch.accessType == access)
                    }
                } else emptyList()

                val matchedAudio = if (sectionType.isBlank() || sectionType == "AUDIO") {
                    repository.getAllAudioSnapshot().filter { a ->
                        a.isVisible && a.categoryId in visibleCats &&
                            (q.isBlank() || a.title.contains(q, true) || a.artistOrReciter.contains(q, true) || a.albumOrSurah.contains(q, true)) &&
                            (access.isBlank() || a.accessType == access)
                    }
                } else emptyList()

                val matchedBooks = if (sectionType.isBlank() || sectionType == "BOOKS") {
                    repository.getAllBooksSnapshot().filter { b ->
                        b.isVisible && b.categoryId in visibleCats &&
                            (q.isBlank() || b.title.contains(q, true) || b.author.contains(q, true)) &&
                            (year == null || b.releaseYear == year) &&
                            (access.isBlank() || b.accessType == access)
                    }
                } else emptyList()

                val matchedApps = if (sectionType.isBlank() || sectionType == "APPS") {
                    repository.getAllAndroidAppsSnapshot().filter { a ->
                        a.isVisible && a.categoryId in visibleCats &&
                            (q.isBlank() || a.name.contains(q, true) || a.developer.contains(q, true)) &&
                            (access.isBlank() || a.accessType == access)
                    }
                } else emptyList()

                val total = matchedSeries.size + matchedEpisodes.size + matchedMovies.size + matchedPrograms.size + matchedLive.size + matchedAudio.size + matchedBooks.size + matchedApps.size
                call.respond(
                    SearchResponse(
                        total = total,
                        series = matchedSeries,
                        episodes = matchedEpisodes,
                        movies = matchedMovies,
                        programs = matchedPrograms,
                        liveChannels = matchedLive,
                        audioFiles = matchedAudio,
                        books = matchedBooks,
                        androidApps = matchedApps
                    )
                )
            }

            // Series Details + Seasons + Episodes
            get("/api/v1/series/{id}") {
                val seriesId = call.parameters["id"]?.toLongOrNull()
                val item = seriesId?.let { repository.getSeriesById(it) }
                if (item == null || !item.isVisible) {
                    call.respond(HttpStatusCode.NotFound, mapOf("error" to "المسلسل غير موجود"))
                    return@get
                }
                val seasons = repository.getSeasonsSnapshot(item.id).filter { it.isVisible }
                val episodes = repository.getAllEpisodesSnapshot()
                    .filter { it.seriesId == item.id && it.status == "ACTIVE" }
                    .sortedBy { it.episodeNumber }
                call.respond(SeriesDetailsResponse(item, seasons, episodes))
            }

                // Pre-check streaming/access permissions for any content (including remote/YouTube)
                get("/api/v1/stream/check/{type}/{id}") {
                    val contentType = call.parameters["type"]?.uppercase() ?: ""
                    val contentId = call.parameters["id"]?.toLongOrNull() ?: 0L
                    val token = call.request.queryParameters["token"] ?: call.request.headers["X-Session-Token"] ?: ""
                    val viewer = if (token.isNotBlank()) repository.getViewerByToken(token) else null
                    val policy = repository.getViewingPolicySnapshot()
                    val resolved = resolveContentMedia(contentType, contentId)
                    if (resolved == null) {
                        call.respond(HttpStatusCode.NotFound, StreamCheckResponse(false, "المحتوى غير متوفر"))
                        return@get
                    }
                    val access = securityManager.checkViewerAccess(
                        viewer = viewer,
                        policy = policy,
                        categoryId = resolved.categoryId,
                        contentAccessType = resolved.accessType,
                        contentKey = "${contentType}_$contentId"
                    )
                    call.respond(
                        StreamCheckResponse(
                            allowed = access.allowed,
                            reason = access.reason,
                            requiresCode = access.requiresSubscriptionCode
                        )
                    )
                }

            // Download permission & metadata check (global + per-content + viewer tier)
            get("/api/v1/download/check/{type}/{id}") {
                val contentType = call.parameters["type"]?.uppercase() ?: ""
                val contentId = call.parameters["id"]?.toLongOrNull() ?: 0L
                val token = call.request.queryParameters["token"] ?: call.request.headers["X-Session-Token"] ?: ""
                val viewer = if (token.isNotBlank()) repository.getViewerByToken(token) else null
                val result = evaluateDownloadAccess(contentType, contentId, viewer, token)
                val statusCode = if (result.allowed || result.requiresCode) HttpStatusCode.OK else HttpStatusCode.Forbidden
                call.respond(statusCode, result)
            }

            // Live Broadcast Studio — Single JPEG Snapshot & MJPEG Live Screen Stream
            get("/live/studio/frame.jpg") {
                val frame = screenBroadcastManager?.latestFrame?.value
                if (frame == null || frame.isEmpty()) {
                    serveRawDrawable(call, R.drawable.img_hero_lounge, ContentType.Image.JPEG)
                    return@get
                }
                call.response.header(HttpHeaders.CacheControl, "no-store, no-cache, must-revalidate")
                call.respondBytes(frame, ContentType.Image.JPEG)
            }

            get("/live/studio/screen.mjpg") {
                val mgr = screenBroadcastManager
                if (mgr == null) {
                    call.respond(HttpStatusCode.ServiceUnavailable, "Live studio screen stream unavailable")
                    return@get
                }
                val boundary = "abotalalframe"
                call.response.header(HttpHeaders.CacheControl, "no-store, no-cache, must-revalidate, pre-check=0, post-check=0")
                call.response.header(HttpHeaders.Pragma, "no-cache")
                call.respondBytesWriter(
                    contentType = ContentType.parse("multipart/x-mixed-replace; boundary=$boundary")
                ) {
                    var lastSeq = -1L
                    while (!isClosedForWrite) {
                        val seq = mgr.currentFrameSeq
                        val frame = mgr.latestFrame.value
                        if (frame != null && frame.isNotEmpty() && seq != lastSeq) {
                            lastSeq = seq
                            val header = "--$boundary\r\nContent-Type: image/jpeg\r\nContent-Length: ${frame.size}\r\n\r\n"
                                .toByteArray(Charsets.US_ASCII)
                            writeFully(header)
                            writeFully(frame)
                            writeFully("\r\n".toByteArray(Charsets.US_ASCII))
                            flush()
                            bytesInCurrentWindow.addAndGet((header.size + frame.size + 2).toLong())
                            totalBytesServedSession.addAndGet((header.size + frame.size + 2).toLong())
                        }
                        delay(80L)
                    }
                }
            }

            // Video/Audio Streaming with HTTP 206 Partial Content (Range Requests) + Remote URL Redirect + Policy Check
            get("/media/stream/{type}/{id}") {
                val contentType = call.parameters["type"]?.uppercase() ?: ""
                val contentId = call.parameters["id"]?.toLongOrNull() ?: 0L
                val token = call.request.queryParameters["token"] ?: call.request.headers["X-Session-Token"] ?: ""
                val viewer = if (token.isNotBlank()) repository.getViewerByToken(token) else null
                val policy = repository.getViewingPolicySnapshot()

                val resolved = resolveContentMedia(contentType, contentId)
                if (resolved == null) {
                    call.respond(HttpStatusCode.NotFound, mapOf("error" to "الملف غير متوفر"))
                    return@get
                }
                val access = securityManager.checkViewerAccess(
                    viewer = viewer,
                    policy = policy,
                    categoryId = resolved.categoryId,
                    contentAccessType = resolved.accessType,
                    contentKey = "${contentType}_$contentId"
                )
                if (!access.allowed) {
                    call.respond(
                        HttpStatusCode.Forbidden,
                        StreamCheckResponse(false, access.reason, access.requiresSubscriptionCode)
                    )
                    return@get
                }

                if (resolved.remoteUrl.isNotBlank() && resolved.filePath.isBlank()) {
                    repository.recordContentView(contentType, contentId)
                    if (viewer != null) {
                        updateSessionContent(viewer, contentType, contentId, resolved.title, "WATCHING")
                    }
                    call.respondRedirect(resolved.remoteUrl, permanent = false)
                    return@get
                }

                val file = storageManager.resolveFile(resolved.filePath)
                if (file == null) {
                    if (resolved.remoteUrl.isNotBlank()) {
                        repository.recordContentView(contentType, contentId)
                        call.respondRedirect(resolved.remoteUrl, permanent = false)
                    } else {
                        call.respond(HttpStatusCode.NotFound, mapOf("error" to "ملف الوسائط مفقود على وحدة التخزين"))
                    }
                    return@get
                }

                val rangeHeader = call.request.headers[HttpHeaders.Range]
                if (rangeHeader == null || rangeHeader.startsWith("bytes=0-")) {
                    repository.recordContentView(contentType, contentId)
                    if (viewer != null) {
                        updateSessionContent(viewer, contentType, contentId, resolved.title, "WATCHING")
                    }
                }
                streamFileWithRange(call, file, LocalStorageManager.detectMimeType(file.name))
            }

            // Static Media Assets (posters, covers, thumbnails, subtitles, PDFs, APKs)
            get("/media/asset") {
                val relPath = call.request.queryParameters["path"] ?: ""
                val token = call.request.queryParameters["token"] ?: ""
                val download = call.request.queryParameters["download"] == "1"
                val contentType = call.request.queryParameters["type"]?.uppercase()
                val contentId = call.request.queryParameters["id"]?.toLongOrNull()

                val file = storageManager.resolveFile(relPath)
                if (file == null) {
                    call.respond(HttpStatusCode.NotFound, mapOf("error" to "الملف غير موجود"))
                    return@get
                }
                val viewer = if (token.isNotBlank()) repository.getViewerByToken(token) else null
                if (viewer?.isBlocked == true) {
                    call.respond(HttpStatusCode.Forbidden, mapOf("error" to "محظور"))
                    return@get
                }
                if (download) {
                    if (contentType != null && contentId != null && contentId > 0L) {
                        val dlCheck = evaluateDownloadAccess(contentType, contentId, viewer, token)
                        if (!dlCheck.allowed) {
                            call.respond(HttpStatusCode.Forbidden, dlCheck)
                            return@get
                        }
                    } else {
                        val cfg = repository.getServerSettingsSnapshot()
                        if (!cfg.downloadsGlobalEnabled || cfg.downloadsDefaultMode == "DISABLED") {
                            call.respond(HttpStatusCode.Forbidden, mapOf("error" to "تم إيقاف التحميل من الإدارة"))
                            return@get
                        }
                    }
                    if (viewer != null) {
                        if (contentType == "APP" && !viewer.canDownloadApps) {
                            call.respond(HttpStatusCode.Forbidden, mapOf("error" to "تم إيقاف صلاحية تحميل التطبيقات لهذا الحساب"))
                            return@get
                        }
                        if (contentType == "BOOK" && !viewer.canDownloadBooks) {
                            call.respond(HttpStatusCode.Forbidden, mapOf("error" to "تم إيقاف صلاحية تحميل الكتب لهذا الحساب"))
                            return@get
                        }
                    }
                }
                if (download && contentType != null && contentId != null) {
                    repository.recordContentView(contentType, contentId)
                }
                if (file.extension.equals("srt", ignoreCase = true) && call.request.queryParameters["vtt"] == "1") {
                    val vtt = "WEBVTT\n\n" + file.readText().replace(",", ".")
                    call.respondText(vtt, ContentType.parse("text/vtt; charset=utf-8"))
                    return@get
                }
                if (download) {
                    call.response.header(
                        HttpHeaders.ContentDisposition,
                        ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, file.name).toString()
                    )
                }
                streamFileWithRange(call, file, LocalStorageManager.detectMimeType(file.name))
            }

            // Viewer Auth & Subscription Codes
            post("/api/v1/auth/register") {
                val req = call.receive<ViewerRegisterRequest>()
                val name = req.displayName.trim()
                val phone = req.phoneNumber.trim()
                val pass = req.password
                if (name.length < 2) {
                    call.respond(HttpStatusCode.BadRequest, RedeemCodeResponse(false, "أدخل الاسم الكامل (حرفين على الأقل)"))
                    return@post
                }
                if (phone.length < 5) {
                    call.respond(HttpStatusCode.BadRequest, RedeemCodeResponse(false, "أدخل رقم هاتف صحيح"))
                    return@post
                }
                if (pass.length < 4) {
                    call.respond(HttpStatusCode.BadRequest, RedeemCodeResponse(false, "كلمة المرور يجب أن تكون 4 أحرف على الأقل"))
                    return@post
                }
                val now = System.currentTimeMillis()
                val existingByPhone = repository.getViewerByPhone(phone)
                if (existingByPhone != null && existingByPhone.approvalStatus == "APPROVED") {
                    call.respond(HttpStatusCode.Conflict, RedeemCodeResponse(false, "رقم الهاتف مسجل ومفعّل بالفعل، يمكنك الدخول من شاشة المشتركين"))
                    return@post
                }
                val (hash, salt) = securityManager.hashViewerPassword(pass)
                val savedViewer = if (existingByPhone != null) {
                    val updated = existingByPhone.copy(
                        displayName = name,
                        passwordHash = hash,
                        passwordSalt = salt,
                        approvalStatus = "PENDING",
                        isAllowed = false,
                        requestedAt = now,
                        lastSeenAt = now
                    )
                    repository.updateViewer(updated)
                    updated
                } else {
                    val remoteIp = call.request.local.remoteAddress
                    val token = req.sessionToken.trim().ifBlank { securityManager.generateSecureToken() }
                    val newViewer = ViewerEntity(
                        sessionToken = token,
                        displayName = name,
                        ipAddress = remoteIp,
                        deviceName = parseDevice(call.request.headers[HttpHeaders.UserAgent].orEmpty()),
                        browserInfo = "تطبيق ABOTALAL للمشاهدين",
                        phoneNumber = phone,
                        passwordHash = hash,
                        passwordSalt = salt,
                        subscriptionType = "FREE",
                        isAllowed = false,
                        approvalStatus = "PENDING",
                        requestedAt = now,
                        firstSeenAt = now,
                        lastSeenAt = now
                    )
                    val newId = repository.upsertViewer(newViewer)
                    newViewer.copy(id = newId)
                }
                repository.logActivity("طلب اشتراك جديد", "$name ($phone) بانتظار موافقة الإدارة", actor = "VIEWER")
                AppNotificationHelper.postSubscriptionRequestNotification(context, name, phone)
                call.respond(
                    RedeemCodeResponse(
                        ok = true,
                        message = "تم إرسال طلب الاشتراك للإدارة بنجاح — بانتظار الموافقة وتحديد الصلاحيات",
                        viewer = toViewerSummary(savedViewer, now)
                    )
                )
            }

            post("/api/v1/auth/login") {
                val req = call.receive<ViewerLoginRequest>()
                val phone = req.phoneNumber.trim()
                val pass = req.password
                val account = repository.getViewerByPhone(phone)
                if (account == null || !securityManager.verifyViewerPassword(pass, account.passwordHash, account.passwordSalt)) {
                    call.respond(HttpStatusCode.Unauthorized, RedeemCodeResponse(false, "رقم الهاتف أو كلمة المرور غير صحيحة"))
                    return@post
                }
                if (account.isBlocked) {
                    call.respond(HttpStatusCode.Forbidden, RedeemCodeResponse(false, "تم حظر هذا الحساب من الإدارة"))
                    return@post
                }
                val now = System.currentTimeMillis()
                if (account.approvalStatus == "PENDING") {
                    call.respond(
                        HttpStatusCode.Forbidden,
                        RedeemCodeResponse(false, "حسابك قيد انتظار موافقة الإدارة وتحديد الصلاحيات", toViewerSummary(account, now))
                    )
                    return@post
                }
                if (account.approvalStatus == "REJECTED") {
                    call.respond(
                        HttpStatusCode.Forbidden,
                        RedeemCodeResponse(false, "تم رفض طلب الاشتراك لهذا الرقم من الإدارة", toViewerSummary(account, now))
                    )
                    return@post
                }
                val updated = account.copy(lastSeenAt = now)
                repository.updateViewer(updated)
                val activeSess = repository.getActiveSessionByToken(updated.sessionToken)
                if (activeSess == null) {
                    repository.upsertSession(
                        ViewerSessionEntity(
                            viewerId = updated.id,
                            sessionToken = updated.sessionToken,
                            ipAddress = call.request.local.remoteAddress,
                            deviceName = updated.deviceName.ifBlank { parseDevice(call.request.headers[HttpHeaders.UserAgent].orEmpty()) },
                            browserInfo = updated.browserInfo.ifBlank { "تطبيق المشاهدين" },
                            playbackState = "BROWSING",
                            startedAt = now,
                            lastHeartbeatAt = now,
                            isActive = true
                        )
                    )
                }
                repository.logActivity("تسجيل دخول مشاهد", "${updated.displayName} ($phone)", actor = "VIEWER")
                call.respond(RedeemCodeResponse(true, "تم تسجيل الدخول بنجاح", toViewerSummary(updated, now)))
            }

            get("/api/v1/auth/status") {
                val token = call.request.queryParameters["token"]?.trim().orEmpty()
                val phone = call.request.queryParameters["phone"]?.trim().orEmpty()
                val viewer = when {
                    token.isNotBlank() -> repository.getViewerByToken(token)
                    phone.isNotBlank() -> repository.getViewerByPhone(phone)
                    else -> null
                }
                if (viewer == null) {
                    call.respond(HttpStatusCode.NotFound, RedeemCodeResponse(false, "الحساب غير موجود"))
                    return@get
                }
                val now = System.currentTimeMillis()
                val msg = when {
                    viewer.isBlocked -> "تم حظر الحساب من الإدارة"
                    viewer.approvalStatus == "PENDING" -> "الطلب قيد مراجعة الإدارة"
                    viewer.approvalStatus == "REJECTED" -> "تم رفض طلب الاشتراك"
                    else -> "الحساب معتمد ومفعّل"
                }
                call.respond(
                    RedeemCodeResponse(
                        ok = !viewer.isBlocked && viewer.approvalStatus == "APPROVED",
                        message = msg,
                        viewer = toViewerSummary(viewer, now)
                    )
                )
            }

            post("/api/v1/subscription/redeem") {
                val req = call.receive<RedeemCodeRequest>()
                val viewer = repository.getViewerByToken(req.sessionToken)
                if (viewer == null) {
                    call.respond(HttpStatusCode.NotFound, RedeemCodeResponse(false, "الجلسة غير موجودة — أعد تحميل الصفحة"))
                    return@post
                }
                val result = repository.redeemSubscriptionCode(viewer, req.code)
                result.onSuccess { (updatedViewer, codeEntity) ->
                    val now = System.currentTimeMillis()
                    repository.logActivity("تفعيل كود اشتراك", "${updatedViewer.displayName} فعّل الكود ${codeEntity.code}", actor = "VIEWER")
                    call.respond(RedeemCodeResponse(true, "تم تفعيل الاشتراك (${codeEntity.label}) بنجاح!", toViewerSummary(updatedViewer, now)))
                }.onFailure { err ->
                    call.respond(HttpStatusCode.BadRequest, RedeemCodeResponse(false, err.message ?: "تعذر تفعيل الكود"))
                }
            }

            get("/api/v1/viewer/me") {
                val token = call.request.queryParameters["token"] ?: ""
                val viewer = if (token.isNotBlank()) repository.getViewerByToken(token) else null
                if (viewer == null) {
                    call.respond(HttpStatusCode.NotFound)
                    return@get
                }
                call.respond(toViewerSummary(viewer, System.currentTimeMillis()))
            }

            post("/api/v1/viewer/behavior") {
                val req = call.receive<ViewerBehaviorRequest>()
                val viewer = repository.getViewerByToken(req.sessionToken)
                if (viewer == null) {
                    call.respond(HttpStatusCode.NotFound, mapOf("ok" to false))
                    return@post
                }
                val now = System.currentTimeMillis()
                repository.recordBehaviorEvent(
                    ViewerBehaviorEventEntity(
                        viewerId = viewer.id,
                        eventType = req.eventType.trim().uppercase().take(32),
                        categoryId = req.categoryId,
                        categoryTitle = req.categoryTitle.trim().take(80),
                        contentType = req.contentType.trim().uppercase().take(32),
                        contentId = req.contentId,
                        contentTitle = req.contentTitle.trim().take(120),
                        subCategory = req.subCategory.trim().take(80),
                        queryText = req.queryText.trim().take(100),
                        durationSec = req.durationSec.coerceAtLeast(0L),
                        createdAt = now
                    )
                )
                repository.updateViewer(viewer.copy(lastSeenAt = now))
                call.respond(mapOf("ok" to true))
            }

            // Viewer Actions
            post("/api/v1/viewer/profile") {
                val req = call.receive<ViewerProfileRequest>()
                val viewer = repository.getViewerByToken(req.sessionToken)
                if (viewer == null) {
                    call.respond(HttpStatusCode.NotFound)
                    return@post
                }
                val cleanName = req.displayName.trim().take(36).ifBlank { viewer.displayName }
                repository.updateViewer(viewer.copy(displayName = cleanName, lastSeenAt = System.currentTimeMillis()))
                call.respond(mapOf("ok" to true, "displayName" to cleanName))
            }

            post("/api/v1/viewer/heartbeat") {
                val req = call.receive<ViewerHeartbeatRequest>()
                val viewer = repository.getViewerByToken(req.sessionToken)
                if (viewer == null) {
                    call.respond(HttpStatusCode.NotFound)
                    return@post
                }
                val now = System.currentTimeMillis()
                repository.updateViewer(
                    viewer.copy(
                        lastSeenAt = now,
                        totalWatchSeconds = viewer.totalWatchSeconds + req.elapsedWatchSec.coerceIn(0, 60)
                    )
                )
                updateSessionContent(viewer, req.contentType, req.contentId, req.contentTitle, req.playbackState)
                if (req.contentType.isNotBlank() && req.contentId > 0 && req.durationSec > 0) {
                    repository.recordWatchProgress(
                        viewer.id, req.contentType, req.contentId, req.contentTitle, req.positionSec, req.durationSec
                    )
                }
                if (req.elapsedWatchSec > 0) {
                    val activeCount = repository.getActiveSessionsSnapshot().size
                    repository.incrementDailyStat(
                        watchSecondsDelta = req.elapsedWatchSec.coerceIn(0, 60),
                        concurrentCount = activeCount
                    )
                }
                call.respond(mapOf("ok" to true, "isBlocked" to viewer.isBlocked))
            }

            post("/api/v1/viewer/favorite") {
                val req = call.receive<FavoriteToggleRequest>()
                val viewer = repository.getViewerByToken(req.sessionToken)
                if (viewer == null) {
                    call.respond(HttpStatusCode.NotFound)
                    return@post
                }
                val added = repository.toggleFavorite(viewer.id, req.contentType, req.contentId)
                call.respond(mapOf("favorited" to added))
            }

            // Chat REST endpoints
            get("/api/v1/chat/history") {
                val token = call.request.queryParameters["token"] ?: ""
                val viewer = repository.getViewerByToken(token)
                if (viewer == null) {
                    call.respond(emptyList<MessageEntity>())
                    return@get
                }
                call.respond(repository.getMessagesForViewer(viewer.id))
            }

            post("/api/v1/chat/send") {
                val req = call.receive<ChatSendRequest>()
                val viewer = repository.getViewerByToken(req.sessionToken)
                if (viewer == null || viewer.isBlocked || viewer.isChatBlocked) {
                    call.respond(HttpStatusCode.Forbidden, mapOf("error" to "الدردشة غير متاحة لهذا الحساب"))
                    return@post
                }
                val text = req.body.trim().take(500)
                if (text.isBlank()) {
                    call.respond(HttpStatusCode.BadRequest)
                    return@post
                }
                val msg = MessageEntity(
                    viewerId = viewer.id,
                    senderType = "VIEWER",
                    senderName = viewer.displayName,
                    body = text
                )
                val id = repository.insertMessage(msg)
                val saved = msg.copy(id = id)
                broadcastChatMessage(saved)
                AppNotificationHelper.postViewerChatNotification(context, viewer.displayName, text)
                call.respond(saved)
            }

            // WebSocket for Live Chat, Notifications, Heartbeats, and Remote Control
            webSocket("/ws/lounge") {
                val token = call.request.queryParameters["token"] ?: ""
                val viewer = if (token.isNotBlank()) repository.getViewerByToken(token) else null
                if (viewer == null || viewer.isBlocked) {
                    close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Unauthorized or blocked"))
                    return@webSocket
                }
                val set = activeSockets.computeIfAbsent(viewer.id) { ConcurrentHashMap.newKeySet() }
                set.add(this)
                try {
                    for (frame in incoming) {
                        if (frame is Frame.Text) {
                            val raw = frame.readText()
                            val env = runCatching { json.decodeFromString<WsEnvelope>(raw) }.getOrNull() ?: continue
                            when (env.type) {
                                "ping" -> send(Frame.Text(json.encodeToString(WsEnvelope("pong", ""))))
                                "chat_send" -> {
                                    val freshViewer = repository.getViewerById(viewer.id) ?: viewer
                                    if (!freshViewer.isBlocked && !freshViewer.isChatBlocked) {
                                        val clean = env.payloadJson.trim().take(500)
                                        if (clean.isNotBlank()) {
                                            val msg = MessageEntity(
                                                viewerId = freshViewer.id,
                                                senderType = "VIEWER",
                                                senderName = freshViewer.displayName,
                                                body = clean
                                            )
                                            val id = repository.insertMessage(msg)
                                            broadcastChatMessage(msg.copy(id = id))
                                            AppNotificationHelper.postViewerChatNotification(context, freshViewer.displayName, clean)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } finally {
                    set.remove(this)
                    if (set.isEmpty()) activeSockets.remove(viewer.id)
                }
            }
        }
    }

    private suspend fun resolveOrRegisterViewer(
        token: String,
        ipAddress: String,
        userAgent: String
    ): ViewerEntity {
        val now = System.currentTimeMillis()
        val policy = repository.getViewingPolicySnapshot()
        val existing = if (token.isNotBlank()) repository.getViewerByToken(token) else null
        val browserName = parseBrowser(userAgent)
        val deviceName = parseDevice(userAgent)

        val viewer = if (existing != null) {
            val updated = existing.copy(
                ipAddress = ipAddress.ifBlank { existing.ipAddress },
                browserInfo = browserName,
                deviceName = deviceName,
                lastSeenAt = now
            )
            repository.updateViewer(updated)
            updated
        } else {
            val newToken = securityManager.generateSecureToken()
            val created = ViewerEntity(
                sessionToken = newToken,
                displayName = "مشاهد ${ipAddress.substringAfterLast('.')}",
                ipAddress = ipAddress,
                deviceName = deviceName,
                browserInfo = browserName,
                subscriptionType = "FREE",
                expiresAt = 0L,
                firstSeenAt = now,
                lastSeenAt = now
            )
            val id = repository.upsertViewer(created)
            repository.logActivity("اتصال مشاهد جديد", "$deviceName ($ipAddress)", ipAddress = ipAddress, actor = "VIEWER")
            created.copy(id = id)
        }

        val activeSess = repository.getActiveSessionByToken(viewer.sessionToken)
        if (activeSess == null) {
            val allActive = repository.getActiveSessionsSnapshot()
            if (allActive.size < policy.maxConcurrentSessions) {
                repository.upsertSession(
                    ViewerSessionEntity(
                        viewerId = viewer.id,
                        sessionToken = viewer.sessionToken,
                        ipAddress = ipAddress,
                        deviceName = deviceName,
                        browserInfo = browserName,
                        playbackState = "BROWSING",
                        startedAt = now,
                        lastHeartbeatAt = now,
                        isActive = true
                    )
                )
            }
        } else {
            repository.upsertSession(activeSess.copy(lastHeartbeatAt = now, ipAddress = ipAddress))
        }
        return viewer
    }

    private suspend fun updateSessionContent(
        viewer: ViewerEntity,
        contentType: String,
        contentId: Long,
        title: String,
        state: String
    ) {
        val sess = repository.getActiveSessionByToken(viewer.sessionToken)
        val now = System.currentTimeMillis()
        if (sess != null) {
            repository.upsertSession(
                sess.copy(
                    currentContentType = contentType.ifBlank { sess.currentContentType },
                    currentContentId = if (contentId > 0) contentId else sess.currentContentId,
                    currentContentTitle = title.ifBlank { sess.currentContentTitle },
                    playbackState = state,
                    lastHeartbeatAt = now,
                    isActive = true
                )
            )
        }
    }

    private data class ResolvedMedia(
        val filePath: String,
        val remoteUrl: String,
        val categoryId: Long,
        val accessType: String,
        val title: String,
        val downloadEnabled: Boolean = true,
        val downloadAccessType: String = "INHERIT",
        val fileSizeBytes: Long = 0L,
        val qualityLabel: String = ""
    )

    private suspend fun evaluateDownloadAccess(
        contentType: String,
        contentId: Long,
        viewer: ViewerEntity?,
        token: String
    ): DownloadCheckResponse {
        val serverCfg = repository.getServerSettingsSnapshot()
        if (!serverCfg.downloadsGlobalEnabled || serverCfg.downloadsDefaultMode == "DISABLED") {
            return DownloadCheckResponse(
                allowed = false,
                reason = "التحميل موقوف حالياً من قبل الإدارة",
                accessMode = "DISABLED"
            )
        }
        val resolved = resolveContentMedia(contentType, contentId)
            ?: return DownloadCheckResponse(false, "المحتوى غير موجود", accessMode = "DISABLED")

        if (!resolved.downloadEnabled || resolved.downloadAccessType.equals("DISABLED", ignoreCase = true)) {
            return DownloadCheckResponse(
                allowed = false,
                reason = "تم إيقاف التحميل لهذا المحتوى من الإدارة",
                accessMode = "DISABLED",
                fileName = resolved.title
            )
        }

        if (viewer?.isBlocked == true) {
            return DownloadCheckResponse(false, "تم حظر هذا الحساب من الإدارة", accessMode = "DISABLED")
        }
        if (contentType == "APP" && viewer != null && !viewer.canDownloadApps) {
            return DownloadCheckResponse(false, "تم إيقاف صلاحية تحميل التطبيقات لحسابك", accessMode = "DISABLED")
        }
        if (contentType == "BOOK" && viewer != null && !viewer.canDownloadBooks) {
            return DownloadCheckResponse(false, "تم إيقاف صلاحية تحميل الكتب لحسابك", accessMode = "DISABLED")
        }

        val effectiveMode = when (resolved.downloadAccessType.uppercase()) {
            "FREE" -> "FREE"
            "PAID" -> "PAID"
            else -> serverCfg.downloadsDefaultMode.uppercase().ifBlank { "FREE" }
        }

        if (effectiveMode == "PAID") {
            val now = System.currentTimeMillis()
            val activePaid = viewer != null &&
                (viewer.subscriptionType == "PAID" || viewer.mikrotikUsername.isNotBlank()) &&
                (viewer.expiresAt == 0L || now <= viewer.expiresAt)
            if (!activePaid) {
                return DownloadCheckResponse(
                    allowed = false,
                    reason = "التحميل متاح للمشتركين المدفوعين فقط — فعّل كود الاشتراك أو سجّل دخولك",
                    requiresCode = true,
                    accessMode = "PAID",
                    fileName = resolved.title,
                    fileSizeBytes = resolved.fileSizeBytes,
                    qualityLabel = resolved.qualityLabel
                )
            }
        }

        val safeRel = resolved.filePath
        val localFile = if (safeRel.isNotBlank()) storageManager.resolveFile(safeRel) else null
        val dlUrl = when {
            safeRel.isNotBlank() && localFile != null -> {
                val encPath = java.net.URLEncoder.encode(safeRel, "UTF-8")
                val encTok = java.net.URLEncoder.encode(token, "UTF-8")
                "/media/asset?path=$encPath&download=1&type=$contentType&id=$contentId&token=$encTok"
            }
            resolved.remoteUrl.isNotBlank() -> resolved.remoteUrl
            else -> ""
        }
        if (dlUrl.isBlank()) {
            return DownloadCheckResponse(
                allowed = false,
                reason = "لا يوجد ملف قابل للتحميل لهذا المحتوى حالياً",
                accessMode = effectiveMode,
                fileName = resolved.title
            )
        }
        val size = localFile?.length() ?: resolved.fileSizeBytes
        val fileName = localFile?.name ?: resolved.title
        return DownloadCheckResponse(
            allowed = true,
            reason = "جاهز للتحميل السريع",
            requiresCode = false,
            accessMode = effectiveMode,
            fileName = fileName,
            fileSizeBytes = size,
            qualityLabel = resolved.qualityLabel,
            downloadUrl = dlUrl
        )
    }

    private suspend fun resolveContentMedia(type: String, id: Long): ResolvedMedia? {
        return when (type) {
            "SERIES" -> {
                val s = repository.getSeriesById(id) ?: return null
                ResolvedMedia("", "", s.categoryId, s.accessType, s.title, s.downloadEnabled, s.downloadAccessType)
            }
            "EPISODE" -> {
                val ep = repository.getEpisodeById(id) ?: return null
                val series = repository.getSeriesById(ep.seriesId)
                val seriesBlocksDownload = series != null && (!series.downloadEnabled || series.downloadAccessType == "DISABLED")
                val effAccess = if (ep.downloadAccessType == "INHERIT" && series != null) series.downloadAccessType else ep.downloadAccessType
                ResolvedMedia(
                    filePath = ep.videoPath,
                    remoteUrl = ep.videoUrl,
                    categoryId = series?.categoryId ?: 0L,
                    accessType = ep.accessType,
                    title = "${series?.title.orEmpty()} - ح${ep.episodeNumber}",
                    downloadEnabled = ep.downloadEnabled && !seriesBlocksDownload,
                    downloadAccessType = effAccess,
                    fileSizeBytes = ep.fileSizeBytes,
                    qualityLabel = ep.qualityLabel
                )
            }
            "MOVIE" -> {
                val m = repository.getMovieById(id) ?: return null
                ResolvedMedia(m.videoPath, m.videoUrl, m.categoryId, m.accessType, m.title, m.downloadEnabled, m.downloadAccessType, m.fileSizeBytes, m.qualityLabel)
            }
            "PROGRAM" -> {
                val p = repository.getProgramById(id) ?: return null
                ResolvedMedia(p.videoPath, p.videoUrl, p.categoryId, p.accessType, p.title, p.downloadEnabled, p.downloadAccessType, p.fileSizeBytes, p.qualityLabel)
            }
            "LIVE" -> {
                val ch = repository.getLiveChannelById(id) ?: return null
                ResolvedMedia("", ch.streamUrl, ch.categoryId, ch.accessType, ch.name, downloadEnabled = false, downloadAccessType = "DISABLED", qualityLabel = ch.qualityLabel)
            }
            "AUDIO" -> {
                val a = repository.getAudioById(id) ?: return null
                ResolvedMedia(a.audioPath, a.audioUrl, a.categoryId, a.accessType, a.title, a.downloadEnabled, a.downloadAccessType, a.fileSizeBytes, "MP3")
            }
            "BOOK" -> {
                val b = repository.getBookById(id) ?: return null
                ResolvedMedia(b.filePath, "", b.categoryId, b.accessType, b.title, b.downloadEnabled, b.downloadAccessType, b.fileSizeBytes, b.fileFormat)
            }
            "APP" -> {
                val app = repository.getAndroidAppById(id) ?: return null
                ResolvedMedia(app.filePath, "", app.categoryId, app.accessType, app.name, app.downloadEnabled, app.downloadAccessType, app.fileSizeBytes, "APK v${app.versionName}")
            }
            else -> null
        }
    }

    private fun toViewerSummary(viewer: ViewerEntity, now: Long): ViewerSummaryDto {
        val activePaid = (viewer.subscriptionType == "PAID" || viewer.mikrotikUsername.isNotBlank()) &&
            (viewer.expiresAt == 0L || now <= viewer.expiresAt)
        return ViewerSummaryDto(
            id = viewer.id,
            sessionToken = viewer.sessionToken,
            displayName = viewer.displayName,
            subscriptionType = viewer.subscriptionType,
            isAllowed = viewer.isAllowed,
            isBlocked = viewer.isBlocked,
            isChatBlocked = viewer.isChatBlocked,
            phoneNumber = viewer.phoneNumber,
            expiresAt = viewer.expiresAt,
            activatedCode = viewer.activatedCode,
            hasActivePaidSubscription = activePaid,
            totalWatchSeconds = viewer.totalWatchSeconds,
            canDownloadApps = viewer.canDownloadApps,
            canDownloadBooks = viewer.canDownloadBooks,
            approvalStatus = viewer.approvalStatus
        )
    }

    private suspend fun streamFileWithRange(
        call: ApplicationCall,
        file: File,
        mimeType: String
    ) {
        val totalLength = file.length()
        val rangeHeader = call.request.headers[HttpHeaders.Range]
        call.response.header(HttpHeaders.AcceptRanges, "bytes")

        var start = 0L
        var end = (totalLength - 1L).coerceAtLeast(0L)
        var isPartial = false

        if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=")) {
            val spec = rangeHeader.removePrefix("bytes=").substringBefore(',').trim()
            val parts = spec.split('-')
            if (parts.size == 2) {
                val s = parts[0].toLongOrNull()
                val e = parts[1].toLongOrNull()
                if (s != null) {
                    start = s.coerceIn(0L, (totalLength - 1L).coerceAtLeast(0L))
                    end = (e ?: (totalLength - 1L)).coerceIn(start, (totalLength - 1L).coerceAtLeast(0L))
                    isPartial = true
                } else if (e != null && totalLength > 0) {
                    start = (totalLength - e).coerceAtLeast(0L)
                    end = totalLength - 1L
                    isPartial = true
                }
            }
        }

        val contentLength = if (totalLength == 0L) 0L else (end - start + 1L)
        if (isPartial) {
            call.response.header(HttpHeaders.ContentRange, "bytes $start-$end/$totalLength")
        }
        val status = if (isPartial) HttpStatusCode.PartialContent else HttpStatusCode.OK
        val contentType = runCatching { ContentType.parse(mimeType) }.getOrDefault(ContentType.Application.OctetStream)

        call.response.header(HttpHeaders.ContentLength, contentLength.toString())
        call.respondBytesWriter(contentType = contentType, status = status) {
            if (contentLength <= 0L) return@respondBytesWriter
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(start)
                val buffer = ByteArray(64 * 1024)
                var remaining = contentLength
                while (remaining > 0) {
                    val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                    val read = raf.read(buffer, 0, toRead)
                    if (read <= 0) break
                    writeFully(buffer, 0, read)
                    remaining -= read
                    bytesInCurrentWindow.addAndGet(read.toLong())
                    totalBytesServedSession.addAndGet(read.toLong())
                }
                flush()
            }
        }
    }

    private suspend fun serveWebAsset(call: ApplicationCall, assetPath: String, contentType: ContentType) {
        val bytes = context.assets.open(assetPath).use { it.readBytes() }
        call.respondBytes(bytes, contentType)
    }

    private suspend fun serveRawDrawable(call: ApplicationCall, resId: Int, contentType: ContentType) {
        val bytes = context.resources.openRawResource(resId).use { it.readBytes() }
        call.respondBytes(bytes, contentType)
    }

    private fun parseBrowser(ua: String): String = when {
        ua.contains("Edg", true) -> "Microsoft Edge"
        ua.contains("OPR", true) || ua.contains("Opera", true) -> "Opera"
        ua.contains("Chrome", true) -> "Google Chrome"
        ua.contains("Firefox", true) -> "Mozilla Firefox"
        ua.contains("Safari", true) -> "Apple Safari"
        else -> "متصفح ويب"
    }

    private fun parseDevice(ua: String): String = when {
        ua.contains("Android", true) -> "هاتف / لوحي Android"
        ua.contains("iPhone", true) -> "iPhone"
        ua.contains("iPad", true) -> "iPad"
        ua.contains("SmartTV", true) || ua.contains("Tizen", true) || ua.contains("Web0S", true) -> "شاشة ذكية Smart TV"
        ua.contains("Windows", true) -> "كمبيوتر Windows"
        ua.contains("Mac OS", true) -> "جهاز Mac"
        else -> "جهاز متصل"
    }
}
