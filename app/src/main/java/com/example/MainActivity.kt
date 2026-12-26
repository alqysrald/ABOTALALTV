package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.notifications.AppNotificationHelper
import com.example.ui.components.CurvedLoungeBottomBar
import com.example.ui.navigation.*
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.AbotalalViewModel
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val pendingNotifIntent = MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyImmersiveMode()
        pendingNotifIntent.value = intent

        setContent {
            AbotalalTVTheme {
                val latestIntent by pendingNotifIntent.collectAsStateWithLifecycle()
                AbotalalRootApp(
                    incomingIntent = latestIntent,
                    onConsumeIntent = { pendingNotifIntent.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNotifIntent.value = intent
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveMode()
        }
    }

    private fun applyImmersiveMode() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())
    }
}

@Composable
fun AbotalalRootApp(
    vm: AbotalalViewModel = viewModel(),
    incomingIntent: Intent? = null,
    onConsumeIntent: () -> Unit = {}
) {
    val context = LocalContext.current
    val authState by vm.authState.collectAsStateWithLifecycle()
    val toastMsg by vm.toastMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(toastMsg) {
        toastMsg?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearToast()
        }
    }

    if (authState.isLoading) {
        Surface(modifier = Modifier.fillMaxSize(), color = DeepNavyVoid) {
            Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
                CircularProgressIndicator(color = RoyalGold)
            }
        }
        return
    }

    if (!authState.isAuthenticated) {
        AuthScreen(
            authState = authState,
            onSetupPassword = vm::setupPassword,
            onLogin = vm::login
        )
        return
    }

    val navController = rememberNavController()
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route.orEmpty()

    val serverStatus by vm.serverStatus.collectAsStateWithLifecycle()
    val serverSettings by vm.serverSettings.collectAsStateWithLifecycle()
    val networkInfo by vm.networkInfo.collectAsStateWithLifecycle()
    val memoryInfo by vm.memoryInfo.collectAsStateWithLifecycle()
    val storageStats by vm.storageStats.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val allSeries by vm.allSeries.collectAsStateWithLifecycle()
    val recentEpisodes by vm.recentEpisodes.collectAsStateWithLifecycle()
    val allMovies by vm.allMovies.collectAsStateWithLifecycle()
    val allPrograms by vm.allPrograms.collectAsStateWithLifecycle()
    val allLive by vm.allLiveChannels.collectAsStateWithLifecycle()
    val allAudio by vm.allAudio.collectAsStateWithLifecycle()
    val allBooks by vm.allBooks.collectAsStateWithLifecycle()
    val allApps by vm.allApps.collectAsStateWithLifecycle()
    val posters by vm.posters.collectAsStateWithLifecycle()
    val viewers by vm.viewers.collectAsStateWithLifecycle()
    val activeSessions by vm.activeSessions.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val unreadMessages by vm.unreadMessagesCount.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val statistics by vm.statistics.collectAsStateWithLifecycle()
    val activityLogs by vm.activityLogs.collectAsStateWithLifecycle()
    val policy by vm.viewingPolicy.collectAsStateWithLifecycle()
    val identity by vm.identityConfig.collectAsStateWithLifecycle()
    val occasion by vm.occasionConfig.collectAsStateWithLifecycle()
    val heroSlides by vm.heroSlides.collectAsStateWithLifecycle()
    val subscriptionCodes by vm.subscriptionCodes.collectAsStateWithLifecycle()
    val behaviorEvents by vm.behaviorEvents.collectAsStateWithLifecycle()
    val episodeDisplayConfig by vm.episodeDisplayConfig.collectAsStateWithLifecycle()
    val heroSliderConfig by vm.heroSliderConfig.collectAsStateWithLifecycle()
    val iconConfig by vm.iconConfig.collectAsStateWithLifecycle()
    val scannedCandidates by vm.scannedCandidates.collectAsStateWithLifecycle()
    val isScanningFolder by vm.isScanningFolder.collectAsStateWithLifecycle()
    val folderImportStatus by vm.folderImportStatus.collectAsStateWithLifecycle()
    val topEpisodes by vm.topEpisodes.collectAsStateWithLifecycle()
    val currentFolder by vm.currentFolder.collectAsStateWithLifecycle()
    val folderFiles by vm.folderFiles.collectAsStateWithLifecycle()
    val orphanedFiles by vm.orphanedFiles.collectAsStateWithLifecycle()
    val activeUpload by vm.activeUpload.collectAsStateWithLifecycle()
    val batchUploads by vm.batchEpisodeUploads.collectAsStateWithLifecycle()
    val mikrotikTest by vm.mikrotikTestResult.collectAsStateWithLifecycle()
    val mikrotikClients by vm.mikrotikClients.collectAsStateWithLifecycle()
    val streamCheck by vm.streamCheckResult.collectAsStateWithLifecycle()
    val fallbackImages by vm.fallbackImages.collectAsStateWithLifecycle()
    val liveStudioOverlay by vm.liveStudioOverlay.collectAsStateWithLifecycle()
    val screenBroadcastState by vm.screenBroadcastState.collectAsStateWithLifecycle()
    val screenLatestFrame by vm.screenLatestFrame.collectAsStateWithLifecycle()
    val isSyncingPlaylist by vm.isSyncingPlaylist.collectAsStateWithLifecycle()
    val viewerAppControl by vm.viewerAppControl.collectAsStateWithLifecycle()
    val mikrotikRulesStatus by vm.mikrotikRulesStatus.collectAsStateWithLifecycle()
    val mikrotikBusy by vm.mikrotikBusy.collectAsStateWithLifecycle()

    // Deep link handling when opening from Android System Notification
    LaunchedEffect(incomingIntent, allSeries, allMovies, allPrograms, allLive, allApps) {
        val intent = incomingIntent ?: return@LaunchedEffect
        val openChat = intent.getBooleanExtra(AppNotificationHelper.EXTRA_NOTIF_OPEN_CHAT, false)
        val cType = intent.getStringExtra(AppNotificationHelper.EXTRA_NOTIF_CONTENT_TYPE).orEmpty()
        val cId = intent.getLongExtra(AppNotificationHelper.EXTRA_NOTIF_CONTENT_ID, 0L)
        if (!openChat && cType.isBlank()) return@LaunchedEffect

        if (openChat) {
            navController.navigate(RouteChatCenter)
            onConsumeIntent()
            return@LaunchedEffect
        }

        when (cType.uppercase()) {
            "SERIES", "EPISODE" -> {
                if (cId > 0L) {
                    navController.navigate(RouteSeriesDetailPreview(cId))
                    onConsumeIntent()
                }
            }
            "MOVIE" -> {
                val m = allMovies.firstOrNull { it.id == cId }
                if (m != null) {
                    val src = m.videoUrl.ifBlank { m.videoPath }
                    val isLocal = m.videoUrl.isBlank() && m.videoPath.isNotBlank()
                    if (src.isNotBlank()) {
                        navController.navigate(RouteVideoPlayer(m.title, src, isLocal, m.subtitlePath))
                    } else {
                        navController.navigate(RouteCategoryContent(m.categoryId))
                    }
                    onConsumeIntent()
                }
            }
            "PROGRAM" -> {
                val p = allPrograms.firstOrNull { it.id == cId }
                if (p != null) {
                    val src = p.videoUrl.ifBlank { p.videoPath }
                    val isLocal = p.videoUrl.isBlank() && p.videoPath.isNotBlank()
                    if (src.isNotBlank()) {
                        navController.navigate(RouteVideoPlayer(p.title, src, isLocal, ""))
                    } else {
                        navController.navigate(RouteCategoryContent(p.categoryId))
                    }
                    onConsumeIntent()
                }
            }
            "LIVE" -> {
                val ch = allLive.firstOrNull { it.id == cId }
                if (ch != null) {
                    navController.navigate(RouteVideoPlayer(ch.name, ch.streamUrl, false, ""))
                } else {
                    navController.navigate(RouteLiveTvManage)
                }
                onConsumeIntent()
            }
            "APP" -> {
                val app = allApps.firstOrNull { it.id == cId }
                if (app != null) {
                    navController.navigate(RouteCategoryContent(app.categoryId))
                    onConsumeIntent()
                }
            }
            else -> {
                navController.navigate(RouteNotifications)
                onConsumeIntent()
            }
        }
    }

    val openLoungeInBrowser: () -> Unit = {
        if (!serverStatus.isRunning) {
            vm.startServer()
        }
        val targetUrl = serverStatus.loungeUrl.ifBlank { "http://${serverStatus.localIp}:${serverSettings.httpPort}" }
        runCatching {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
            context.startActivity(viewIntent)
        }.onFailure {
            vm.showToast("تعذر فتح المتصفح: $targetUrl")
        }
    }

    val showTopLevelNav = currentRoute.contains("RouteDashboard") ||
        currentRoute.contains("RouteContentHub") ||
        currentRoute.contains("RouteQuickControls") ||
        currentRoute.contains("RouteReports") ||
        currentRoute.contains("RouteAboutDeveloper")

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = IceCanvas,
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    CurvedLoungeBottomBar(
                        currentRoute = currentRoute,
                        unreadMessages = unreadMessages,
                        onNavigateContent = { navController.navigate(RouteContentHub) { launchSingleTop = true } },
                        onNavigateQuickControls = { navController.navigate(RouteQuickControls) { launchSingleTop = true } },
                        onNavigateHome = { navController.navigate(RouteDashboard) { launchSingleTop = true } },
                        onNavigateReports = { navController.navigate(RouteReports) { launchSingleTop = true } },
                        onNavigateAbout = { navController.navigate(RouteAboutDeveloper) { launchSingleTop = true } }
                    )
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (showTopLevelNav && useRail) {
                    NavigationRail(containerColor = IceCardSurface) {
                        NavigationRailItem(
                            selected = currentRoute.contains("RouteDashboard"),
                            onClick = { navController.navigate(RouteDashboard) { launchSingleTop = true } },
                            icon = { Icon(Icons.Default.Home, contentDescription = "الرئيسية") },
                            label = { Text("الرئيسية") },
                            modifier = Modifier.testTag("rail_dashboard")
                        )
                        NavigationRailItem(
                            selected = currentRoute.contains("RouteContentHub"),
                            onClick = { navController.navigate(RouteContentHub) { launchSingleTop = true } },
                            icon = { Icon(Icons.Default.PlayCircleFilled, contentDescription = "المحتوى") },
                            label = { Text("المحتوى") },
                            modifier = Modifier.testTag("rail_content")
                        )
                        NavigationRailItem(
                            selected = currentRoute.contains("RouteQuickControls"),
                            onClick = { navController.navigate(RouteQuickControls) { launchSingleTop = true } },
                            icon = {
                                BadgedBox(badge = { if (unreadMessages > 0) Badge { Text("$unreadMessages") } }) {
                                    Icon(Icons.Default.Tune, contentDescription = "التحكم السريع")
                                }
                            },
                            label = { Text("التحكم السريع") }
                        )
                        NavigationRailItem(
                            selected = currentRoute.contains("RouteReports"),
                            onClick = { navController.navigate(RouteReports) { launchSingleTop = true } },
                            icon = { Icon(Icons.Default.BarChart, contentDescription = "التقارير") },
                            label = { Text("التقارير") }
                        )
                        NavigationRailItem(
                            selected = currentRoute.contains("RouteAboutDeveloper"),
                            onClick = { navController.navigate(RouteAboutDeveloper) { launchSingleTop = true } },
                            icon = { Icon(Icons.Default.Info, contentDescription = "حول التطبيق") },
                            label = { Text("حول التطبيق") }
                        )
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = RouteDashboard,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    composable<RouteDashboard> {
                        DashboardScreen(
                            serverStatus = serverStatus,
                            serverSettings = serverSettings,
                            networkInfo = networkInfo,
                            memoryInfo = memoryInfo,
                            storageStats = storageStats,
                            activeSessions = activeSessions,
                            viewers = viewers,
                            series = allSeries,
                            recentEpisodes = recentEpisodes,
                            statistics = statistics,
                            unreadMessages = unreadMessages,
                            notifications = notifications,
                            activityLogs = activityLogs,
                            heroSlides = heroSlides,
                            sliderConfig = heroSliderConfig,
                            resolveLocalFile = vm.storage::resolveFile,
                            onStartServer = vm::startServer,
                            onStopServer = vm::stopServer,
                            onRestartServer = vm::restartServer,
                            onOpenInBrowser = openLoungeInBrowser,
                            onUpdateEndpoint = { ip, port, alias -> vm.updateServerEndpoint(ip, port, alias) },
                            onResetEndpoint = vm::resetCustomEndpoint,
                            onCopyUrl = { url -> vm.showToast("تم نسخ الرابط: $url") },
                            onOpenSeries = { seriesId -> navController.navigate(RouteSeriesDetailPreview(seriesId)) },
                            onNavigate = { key ->
                                when (key) {
                                    "content" -> navController.navigate(RouteContentHub) { launchSingleTop = true }
                                    "viewer_control" -> navController.navigate(RouteViewerAppControl)
                                    "live_tv" -> navController.navigate(RouteLiveTvManage)
                                    "live_studio" -> navController.navigate(RouteLiveStudio)
                                    "tv_programs" -> {
                                        val tvCat = categories.firstOrNull { it.slug == "tv_programs" }
                                        if (tvCat != null) navController.navigate(RouteCategoryContent(tvCat.id))
                                        else navController.navigate(RouteContentHub)
                                    }
                                    "new_episodes" -> navController.navigate(RouteNewEpisodesManage)
                                    "search" -> navController.navigate(RouteAdvancedSearch)
                                    "quick_controls" -> navController.navigate(RouteQuickControls)
                                    "viewers" -> navController.navigate(RouteViewers)
                                    "subscriptions" -> navController.navigate(RouteSubscriptions)
                                    "identity" -> navController.navigate(RouteIdentitySettings)
                                    "occasions" -> navController.navigate(RouteOccasions)
                                    "files" -> navController.navigate(RouteFileManager)
                                    "policy" -> navController.navigate(RoutePolicyAndMikrotik)
                                    "reports" -> navController.navigate(RouteReports)
                                    "settings" -> navController.navigate(RouteSettings)
                                    "chat" -> navController.navigate(RouteChatCenter)
                                    "notifications" -> navController.navigate(RouteNotifications)
                                    "about" -> navController.navigate(RouteAboutDeveloper)
                                }
                            }
                        )
                    }

                    composable<RouteContentHub> {
                        ContentHubScreen(
                            categories = categories,
                            series = allSeries,
                            recentEpisodes = recentEpisodes,
                            movies = allMovies,
                            programs = allPrograms,
                            liveChannels = allLive,
                            audioFiles = allAudio,
                            books = allBooks,
                            apps = allApps,
                            activeViewersCount = activeSessions.size,
                            serverStatus = serverStatus,
                            iconConfig = iconConfig,
                            resolveLocalFile = vm.storage::resolveFile,
                            onImportMedia = vm::importFileViaSaf,
                            onOpenCategory = { cat -> navController.navigate(RouteCategoryContent(cat.id)) },
                            onOpenSeriesDetail = { seriesId -> navController.navigate(RouteSeriesDetailPreview(seriesId)) },
                            onOpenNewEpisodes = { navController.navigate(RouteNewEpisodesManage) },
                            onOpenSearch = { navController.navigate(RouteAdvancedSearch) },
                            onOpenSettings = { navController.navigate(RouteSettings) },
                            onAddCategory = vm::addCategory,
                            onUpdateCategory = vm::updateCategory,
                            onMoveCategory = vm::moveCategoryOrder
                        )
                    }

                    composable<RouteQuickControls> {
                        QuickControlsScreen(
                            serverStatus = serverStatus,
                            serverSettings = serverSettings,
                            networkInfo = networkInfo,
                            categories = categories,
                            episodeDisplayConfig = episodeDisplayConfig,
                            onStartServer = vm::startServer,
                            onStopServer = vm::stopServer,
                            onRestartServer = vm::restartServer,
                            onOpenInBrowser = openLoungeInBrowser,
                            onUpdateEndpoint = { ip, port, alias -> vm.updateServerEndpoint(ip, port, alias) },
                            onResetEndpoint = vm::resetCustomEndpoint,
                            onSaveServerSettings = vm::saveServerSettings,
                            onSaveEpisodeDisplay = vm::saveEpisodeDisplayConfig,
                            onUpdateCategory = vm::updateCategory,
                            onMoveCategory = vm::moveCategoryOrder,
                            onOpenNewEpisodesManage = { navController.navigate(RouteNewEpisodesManage) },
                            onOpenChat = { navController.navigate(RouteChatCenter) },
                            onOpenNotifications = { navController.navigate(RouteNotifications) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteAboutDeveloper> {
                        AboutDeveloperScreen(onBack = { navController.popBackStack() })
                    }

                    composable<RouteAdvancedSearch> {
                        AdvancedSearchScreen(
                            series = allSeries,
                            movies = allMovies,
                            programs = allPrograms,
                            liveChannels = allLive,
                            recentEpisodes = recentEpisodes,
                            audioFiles = allAudio,
                            books = allBooks,
                            apps = allApps,
                            resolveLocalFile = vm.storage::resolveFile,
                            onOpenSeries = { seriesId -> navController.navigate(RouteSeriesDetailPreview(seriesId)) },
                            onPlayMedia = { title, src, isLocal, sub ->
                                navController.navigate(RouteVideoPlayer(title, src, isLocal, sub))
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteNewEpisodesManage> {
                        NewEpisodesManageScreen(
                            recentEpisodes = recentEpisodes,
                            seriesList = allSeries,
                            serverSettings = serverSettings,
                            episodeDisplayConfig = episodeDisplayConfig,
                            resolveLocalFile = vm.storage::resolveFile,
                            onToggleSection = vm::updateNewEpisodesSettings,
                            onSaveEpisodeDisplay = vm::saveEpisodeDisplayConfig,
                            onToggleEpisodeVisibility = { ep ->
                                vm.saveEpisode(ep.copy(status = if (ep.status == "ACTIVE") "HIDDEN" else "ACTIVE"))
                            },
                            onDeleteEpisode = vm::deleteEpisode,
                            onPlayEpisode = { title, src, isLocal, sub ->
                                navController.navigate(RouteVideoPlayer(title, src, isLocal, sub))
                            },
                            onOpenSeriesManage = { seriesId -> navController.navigate(RouteSeriesManage(seriesId)) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteLiveTvManage> {
                        LiveTvManageScreen(
                            liveCategories = categories,
                            liveChannels = allLive,
                            resolveLocalFile = vm.storage::resolveFile,
                            onAddChannel = { catId -> navController.navigate(RouteLiveChannelEditor(catId)) },
                            onEditChannel = { catId, chId -> navController.navigate(RouteLiveChannelEditor(catId, chId)) },
                            onToggleChannel = { ch -> vm.saveLiveChannel(ch.copy(isStreamingEnabled = !ch.isStreamingEnabled)) },
                            onDeleteChannel = vm::deleteLiveChannel,
                            onPlayChannel = { ch ->
                                navController.navigate(RouteVideoPlayer(ch.name, ch.streamUrl, false, ""))
                            },
                            onOpenStudio = { navController.navigate(RouteLiveStudio) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteLiveStudio> {
                        LiveBroadcastStudioScreen(
                            overlayConfig = liveStudioOverlay,
                            screenState = screenBroadcastState,
                            latestScreenFrame = screenLatestFrame,
                            serverStatus = serverStatus,
                            resolveLocalFile = vm.storage::resolveFile,
                            onImportMedia = vm::importFileViaSaf,
                            onSaveOverlay = { cfg -> vm.saveLiveStudioOverlay(cfg, pushNow = true) },
                            onSetPaused = vm::setScreenBroadcastPaused,
                            onStopScreenBroadcast = vm::stopScreenBroadcast,
                            availableMovies = allMovies,
                            availableChannels = allLive,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteViewerAppControl> {
                        ViewerAppControlScreen(
                            config = viewerAppControl,
                            categories = categories,
                            onSaveConfig = vm::saveViewerAppControl,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteCategoryContent> { entry ->
                        val args = entry.toRoute<RouteCategoryContent>()
                        val cat = categories.firstOrNull { it.id == args.categoryId }
                        if (cat != null) {
                            CategoryContentScreen(
                                category = cat,
                                series = allSeries,
                                recentEpisodes = recentEpisodes,
                                movies = allMovies,
                                programs = allPrograms,
                                liveChannels = allLive,
                                audioFiles = allAudio,
                                books = allBooks,
                                apps = allApps,
                                resolveLocalFile = vm.storage::resolveFile,
                                onBack = { navController.popBackStack() },
                                onAddNew = {
                                    when (cat.sectionType) {
                                        "SERIES" -> navController.navigate(RouteSeriesEditor(cat.id))
                                        "MOVIES" -> navController.navigate(RouteMovieEditor(cat.id))
                                        "PROGRAMS" -> navController.navigate(RouteProgramEditor(cat.id))
                                        "LIVE" -> navController.navigate(RouteLiveChannelEditor(cat.id))
                                        "AUDIO" -> navController.navigate(RouteAudioEditor(cat.id))
                                        "BOOKS" -> navController.navigate(RouteBookEditor(cat.id))
                                        "APPS" -> navController.navigate(RouteAppEditor(cat.id))
                                    }
                                },
                                onUpdateCategory = vm::updateCategory,
                                onOpenSeriesDetail = { id -> navController.navigate(RouteSeriesDetailPreview(id)) },
                                onEditSeries = { id -> navController.navigate(RouteSeriesEditor(cat.id, id)) },
                                onManageSeries = { id -> navController.navigate(RouteSeriesManage(id)) },
                                onDeleteSeries = vm::deleteSeries,
                                onToggleSeries = { s -> vm.saveSeries(s.copy(isVisible = !s.isVisible)) },
                                onEditMovie = { id -> navController.navigate(RouteMovieEditor(cat.id, id)) },
                                onDeleteMovie = vm::deleteMovie,
                                onToggleMovie = { m -> vm.saveMovie(m.copy(isVisible = !m.isVisible)) },
                                onEditProgram = { id -> navController.navigate(RouteProgramEditor(cat.id, id)) },
                                onDeleteProgram = vm::deleteProgram,
                                onToggleProgram = { p -> vm.saveProgram(p.copy(isVisible = !p.isVisible)) },
                                onEditLive = { id -> navController.navigate(RouteLiveChannelEditor(cat.id, id)) },
                                onDeleteLive = vm::deleteLiveChannel,
                                onToggleLive = { ch -> vm.saveLiveChannel(ch.copy(isStreamingEnabled = !ch.isStreamingEnabled)) },
                                onEditAudio = { id -> navController.navigate(RouteAudioEditor(cat.id, id)) },
                                onDeleteAudio = vm::deleteAudio,
                                onEditBook = { id -> navController.navigate(RouteBookEditor(cat.id, id)) },
                                onDeleteBook = vm::deleteBook,
                                onEditApp = { id -> navController.navigate(RouteAppEditor(cat.id, id)) },
                                onDeleteApp = vm::deleteAndroidApp,
                                onOpenNewEpisodesScreen = { navController.navigate(RouteNewEpisodesManage) },
                                onOpenLiveCenterScreen = { navController.navigate(RouteLiveTvManage) },
                                onOpenFolderImport = { catId, secType ->
                                    navController.navigate(RouteFolderImport(catId, secType))
                                },
                                onOpenSubscriptions = { navController.navigate(RouteSubscriptions) },
                                onPlayMedia = { title, src, isLocal, sub ->
                                    navController.navigate(RouteVideoPlayer(title, src, isLocal, sub))
                                }
                            )
                        }
                    }

                    composable<RouteSeriesDetailPreview> { entry ->
                        val args = entry.toRoute<RouteSeriesDetailPreview>()
                        val s = allSeries.firstOrNull { it.id == args.seriesId }
                        val seasons by vm.observeSeasons(args.seriesId).collectAsStateWithLifecycle(emptyList())
                        val episodes by vm.observeEpisodes(args.seriesId).collectAsStateWithLifecycle(emptyList())
                        if (s != null) {
                            val similar = remember(allSeries, s) {
                                allSeries.filter { it.id != s.id && (it.subCategory == s.subCategory || it.categoryId == s.categoryId) }
                            }
                            SeriesDetailPreviewScreen(
                                series = s,
                                seasons = seasons,
                                episodes = episodes,
                                similarSeries = similar,
                                episodeDisplayConfig = episodeDisplayConfig,
                                resolveLocalFile = vm.storage::resolveFile,
                                onPlayEpisode = { title, src, isLocal, sub ->
                                    navController.navigate(RouteVideoPlayer(title, src, isLocal, sub))
                                },
                                onManageSeasons = { navController.navigate(RouteSeriesManage(s.id)) },
                                onEditSeries = { navController.navigate(RouteSeriesEditor(s.categoryId, s.id)) },
                                onOpenSeries = { id -> navController.navigate(RouteSeriesDetailPreview(id)) },
                                onOpenSearch = { navController.navigate(RouteAdvancedSearch) },
                                onHome = { navController.navigate(RouteDashboard) { launchSingleTop = true } },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable<RouteSeriesEditor> { entry ->
                        val args = entry.toRoute<RouteSeriesEditor>()
                        val existing = allSeries.firstOrNull { it.id == args.seriesId }
                        SeriesEditorScreen(
                            categoryId = args.categoryId,
                            existingSeries = existing,
                            activeUpload = activeUpload,
                            resolveLocalFile = vm.storage::resolveFile,
                            onImportMedia = vm::importFileViaSaf,
                            onCancelUpload = vm::cancelActiveUpload,
                            onSave = { s ->
                                vm.saveSeries(s) { savedId ->
                                    navController.popBackStack()
                                    navController.navigate(RouteSeriesDetailPreview(savedId))
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteSeriesManage> { entry ->
                        val args = entry.toRoute<RouteSeriesManage>()
                        val s = allSeries.firstOrNull { it.id == args.seriesId }
                        val seasons by vm.observeSeasons(args.seriesId).collectAsStateWithLifecycle(emptyList())
                        val episodes by vm.observeEpisodes(args.seriesId).collectAsStateWithLifecycle(emptyList())
                        if (s != null) {
                            SeriesManageScreen(
                                series = s,
                                seasons = seasons,
                                episodes = episodes,
                                batchUploads = batchUploads,
                                activeUpload = activeUpload,
                                streamCheckResult = streamCheck,
                                onAddSeason = { num, title -> vm.addSeason(s.id, num, title) },
                                onUpdateSeason = vm::updateSeason,
                                onDeleteSeason = vm::deleteSeason,
                                onSaveEpisode = vm::saveEpisode,
                                onDeleteEpisode = vm::deleteEpisode,
                                onImportMedia = vm::importFileViaSaf,
                                onTestStreamUrl = vm::testLiveStreamUrl,
                                onClearStreamCheck = vm::clearStreamCheckResult,
                                onCancelUpload = vm::cancelActiveUpload,
                                onBatchUploadEpisodes = { seasonId, startEp, q, acc, uris ->
                                    vm.uploadBatchEpisodes(s.id, seasonId, startEp, q, acc, uris)
                                },
                                onCancelBatch = vm::cancelBatchEpisodeUpload,
                                onOpenFolderImport = { seriesId, seasonId ->
                                    navController.navigate(RouteFolderImport(s.categoryId, "SERIES", seriesId, seasonId))
                                },
                                onPlayEpisode = { title, src, isLocal, sub ->
                                    navController.navigate(RouteVideoPlayer(title, src, isLocal, sub))
                                },
                                isSyncingPlaylist = isSyncingPlaylist,
                                onSyncYoutubePlaylist = { url -> vm.syncSeriesYoutubePlaylist(s.id, url) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable<RouteFolderImport> { entry ->
                        val args = entry.toRoute<RouteFolderImport>()
                        val catTitle = categories.firstOrNull { it.id == args.categoryId }?.title ?: "استيراد مجلد"
                        FolderImportScreen(
                            categoryTitle = catTitle,
                            sectionType = args.sectionType,
                            targetSeriesId = args.targetSeriesId,
                            targetSeasonId = args.targetSeasonId,
                            scannedCandidates = scannedCandidates,
                            isScanning = isScanningFolder,
                            importStatus = folderImportStatus,
                            onScanSafTree = vm::scanSafTree,
                            onScanInternalFolder = vm::scanInternalStorageFolder,
                            onImportSelected = vm::importScannedItems,
                            onClearScanned = vm::clearScannedCandidates,
                            categoryId = args.categoryId,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteSubscriptions> {
                        SubscriptionsAndAccountsScreen(
                            codes = subscriptionCodes,
                            viewers = viewers,
                            categories = categories,
                            onGenerateCodes = vm::generateSubscriptionCodes,
                            onToggleCode = vm::toggleSubscriptionCode,
                            onDeleteCode = vm::deleteSubscriptionCode,
                            onCreateOrUpdateViewerAccount = vm::createOrUpdateViewerAccount,
                            onApprovePendingViewer = vm::approvePendingViewer,
                            onRejectPendingViewer = vm::rejectPendingViewer,
                            onExtendViewerSubscription = vm::extendViewerSubscription,
                            onSendExpiryAlert = vm::sendExpiryAlertToViewer,
                            onDeleteViewer = vm::deleteViewerAccount,
                            onCopyCode = { code -> vm.showToast("تم نسخ كود الاشتراك: $code") },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteMovieEditor> { entry ->
                        val args = entry.toRoute<RouteMovieEditor>()
                        MovieEditorScreen(
                            categoryId = args.categoryId,
                            existing = allMovies.firstOrNull { it.id == args.movieId },
                            activeUpload = activeUpload,
                            streamCheckResult = streamCheck,
                            resolveLocalFile = vm.storage::resolveFile,
                            onImportMedia = vm::importFileViaSaf,
                            onTestStreamUrl = vm::testLiveStreamUrl,
                            onClearStreamCheck = vm::clearStreamCheckResult,
                            onCancelUpload = vm::cancelActiveUpload,
                            onSave = { m -> vm.saveMovie(m) { navController.popBackStack() } },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteProgramEditor> { entry ->
                        val args = entry.toRoute<RouteProgramEditor>()
                        val catTitle = categories.firstOrNull { it.id == args.categoryId }?.title ?: "محتوى"
                        ProgramEditorScreen(
                            categoryId = args.categoryId,
                            categoryTitle = catTitle,
                            existing = allPrograms.firstOrNull { it.id == args.programId },
                            activeUpload = activeUpload,
                            streamCheckResult = streamCheck,
                            onImportMedia = vm::importFileViaSaf,
                            onTestStreamUrl = vm::testLiveStreamUrl,
                            onClearStreamCheck = vm::clearStreamCheckResult,
                            onCancelUpload = vm::cancelActiveUpload,
                            onSave = { p -> vm.saveProgram(p) { navController.popBackStack() } },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteLiveChannelEditor> { entry ->
                        val args = entry.toRoute<RouteLiveChannelEditor>()
                        LiveChannelEditorScreen(
                            categoryId = args.categoryId,
                            existing = allLive.firstOrNull { it.id == args.channelId },
                            streamCheckResult = streamCheck,
                            onImportMedia = vm::importFileViaSaf,
                            onTestStreamUrl = vm::testLiveStreamUrl,
                            onClearCheck = vm::clearStreamCheckResult,
                            onSave = { ch -> vm.saveLiveChannel(ch) { navController.popBackStack() } },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteAudioEditor> { entry ->
                        val args = entry.toRoute<RouteAudioEditor>()
                        AudioEditorScreen(
                            categoryId = args.categoryId,
                            existing = allAudio.firstOrNull { it.id == args.audioId },
                            activeUpload = activeUpload,
                            onImportMedia = vm::importFileViaSaf,
                            onCancelUpload = vm::cancelActiveUpload,
                            onSave = { a -> vm.saveAudio(a) { navController.popBackStack() } },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteBookEditor> { entry ->
                        val args = entry.toRoute<RouteBookEditor>()
                        BookEditorScreen(
                            categoryId = args.categoryId,
                            existing = allBooks.firstOrNull { it.id == args.bookId },
                            activeUpload = activeUpload,
                            onImportMedia = vm::importFileViaSaf,
                            onCancelUpload = vm::cancelActiveUpload,
                            onSave = { b -> vm.saveBook(b) { navController.popBackStack() } },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteAppEditor> { entry ->
                        val args = entry.toRoute<RouteAppEditor>()
                        AppEditorScreen(
                            categoryId = args.categoryId,
                            existing = allApps.firstOrNull { it.id == args.appId },
                            activeUpload = activeUpload,
                            resolveLocalFile = vm.storage::resolveFile,
                            onImportMedia = vm::importFileViaSaf,
                            onExtractApkInfo = vm::extractApkInfo,
                            onCancelUpload = vm::cancelActiveUpload,
                            onSave = { a -> vm.saveAndroidApp(a) { navController.popBackStack() } },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteFileManager> {
                        FileManagerScreen(
                            currentFolder = currentFolder,
                            files = folderFiles,
                            orphanedFiles = orphanedFiles,
                            storageStats = storageStats,
                            activeUpload = activeUpload,
                            onOpenFolder = vm::openFolder,
                            onCreateFolder = vm::createFolder,
                            onRenameFile = vm::renameStoredFile,
                            onMoveFile = vm::moveStoredFile,
                            onDeleteFile = vm::deleteStoredFile,
                            onScanOrphans = vm::scanOrphanedFiles,
                            onImportFile = vm::importFileViaSaf,
                            onCancelUpload = vm::cancelActiveUpload,
                            onPlayVideo = { title, path -> navController.navigate(RouteVideoPlayer(title, path, true)) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteIdentitySettings> {
                        IdentitySettingsScreen(
                            identity = identity,
                            posters = posters,
                            categories = categories,
                            heroSlides = heroSlides,
                            sliderConfig = heroSliderConfig,
                            iconConfig = iconConfig,
                            series = allSeries,
                            movies = allMovies,
                            programs = allPrograms,
                            liveChannels = allLive,
                            apps = allApps,
                            resolveLocalFile = vm.storage::resolveFile,
                            onImportMedia = vm::importFileViaSaf,
                            onSaveIdentity = vm::saveIdentity,
                            onAddPoster = vm::addPoster,
                            onDeletePoster = vm::deletePoster,
                            onUpdateCategory = vm::updateCategory,
                            onMoveCategory = vm::moveCategoryOrder,
                            onSaveHeroSliderConfig = vm::saveHeroSliderConfig,
                            onSaveHeroSlide = vm::saveHeroSlide,
                            onDeleteHeroSlide = vm::deleteHeroSlide,
                            onSaveIconConfig = vm::saveIconConfig,
                            fallbackImages = fallbackImages,
                            onSaveFallbackImages = vm::saveFallbackImages,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteOccasions> {
                        OccasionsScreen(
                            occasion = occasion,
                            onImportMedia = vm::importFileViaSaf,
                            onSaveOccasion = vm::saveOccasion,
                            onRestoreOriginal = vm::restoreOriginalDesign,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteViewers> {
                        ViewersScreen(
                            viewers = viewers,
                            activeSessions = activeSessions,
                            categories = categories,
                            behaviorEvents = behaviorEvents,
                            onToggleBlock = vm::toggleBlockViewer,
                            onToggleChatBlock = vm::toggleChatBlockViewer,
                            onUpdateSubscription = vm::updateViewerSubscription,
                            onUpdateBlockedCategories = vm::updateViewerBlockedCategories,
                            onDisconnectSession = vm::disconnectSession,
                            onSendDirectMessage = vm::sendDirectAdminMessage,
                            onOpenSubscriptions = { navController.navigate(RouteSubscriptions) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RoutePolicyAndMikrotik> {
                        PolicyAndMikrotikScreen(
                            policy = policy,
                            categories = categories,
                            testResult = mikrotikTest,
                            hotspotClients = mikrotikClients,
                            liveHostIp = serverStatus.localIp,
                            livePort = serverSettings.httpPort,
                            onCopyScript = { vm.showToast("تم نسخ أوامر MikroTik جاهزة للصق") },
                            onSavePolicy = vm::saveViewingPolicy,
                            onTestMikrotik = vm::testMikrotikConnection,
                            onPushRule = vm::pushMikrotikAddressListRule,
                            rulesStatus = mikrotikRulesStatus,
                            mikrotikBusy = mikrotikBusy,
                            onInspectRules = vm::inspectMikrotikRules,
                            onActivateAbotalal = vm::activateAbotalalInMikrotik,
                            onToggleRulesEnabled = vm::toggleMikrotikAbotalalRules,
                            onRemoveAllRules = vm::removeMikrotikAbotalalRules,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteChatCenter> {
                        ChatCenterScreen(
                            viewers = viewers,
                            messages = messages,
                            onSendDirect = vm::sendDirectAdminMessage,
                            onSendBroadcast = vm::sendBroadcastAdminMessage,
                            onMarkRead = vm::markConversationRead,
                            onDeleteConversation = vm::deleteConversation,
                            onToggleChatBlock = vm::toggleChatBlockViewer,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteNotifications> {
                        NotificationsScreen(
                            notifications = notifications,
                            viewers = viewers,
                            categories = categories,
                            onSendNotification = vm::createAndSendNotification,
                            onToggleNotification = vm::toggleNotification,
                            onDeleteNotification = vm::deleteNotification,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteReports> {
                        ReportsScreen(
                            statistics = statistics,
                            series = allSeries,
                            movies = allMovies,
                            topEpisodes = topEpisodes,
                            viewers = viewers,
                            activeSessions = activeSessions,
                            messages = messages,
                            notifications = notifications,
                            behaviorEvents = behaviorEvents,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteSettings> {
                        SettingsScreen(
                            serverSettings = serverSettings,
                            serverStatus = serverStatus,
                            networkInfo = networkInfo,
                            hardwareInfo = vm.network.getDeviceHardwareSummary(),
                            activityLogs = activityLogs,
                            onSaveServerSettings = vm::saveServerSettings,
                            onUpdateEndpoint = vm::updateServerEndpoint,
                            onResetEndpoint = vm::resetCustomEndpoint,
                            onTestServer = vm::testServerHealth,
                            onNavigatePolicy = { navController.navigate(RoutePolicyAndMikrotik) },
                            onNavigateIdentity = { navController.navigate(RouteIdentitySettings) },
                            onNavigateOccasions = { navController.navigate(RouteOccasions) },
                            onNavigateAbout = { navController.navigate(RouteAboutDeveloper) },
                            onChangePassword = vm::changeAdminPassword,
                            onLogoutAll = vm::logoutAllAdminSessions,
                            onExportBackup = vm::exportBackup,
                            onRestoreBackup = vm::restoreBackup,
                            onClearLogs = vm::clearLogs,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteVideoPlayer> { entry ->
                        val args = entry.toRoute<RouteVideoPlayer>()
                        VideoPlayerScreen(
                            title = args.title,
                            sourcePathOrUrl = args.source,
                            isLocalFile = args.isLocalFile,
                            subtitlePath = args.subtitlePath,
                            resolveLocalFile = vm.storage::resolveFile,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
