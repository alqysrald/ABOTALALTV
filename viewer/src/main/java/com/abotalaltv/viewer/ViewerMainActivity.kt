package com.abotalaltv.viewer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abotalaltv.viewer.model.*
import com.abotalaltv.viewer.notifications.ViewerNotificationHelper
import com.abotalaltv.viewer.theme.*
import com.abotalaltv.viewer.ui.components.ViewerLuxuryBackground
import com.abotalaltv.viewer.ui.components.viewerDarkFieldColors
import com.abotalaltv.viewer.ui.screens.*
import com.abotalaltv.viewer.viewmodel.ConnectionStage
import com.abotalaltv.viewer.viewmodel.ViewerUiState
import com.abotalaltv.viewer.viewmodel.ViewerViewModel

private enum class PortalRoute {
    PORTAL,
    LOGIN,
    REGISTER,
    LOUNGE
}

private enum class LoungeTab(val label: String) {
    HOME("الرئيسية"),
    CATEGORIES("الأقسام"),
    SEARCH("بحث"),
    NOTIFS_FAV("الإشعارات"),
    ACCOUNT("حسابي")
}

class ViewerMainActivity : ComponentActivity() {
    private val viewModel: ViewerViewModel by viewModels()
    private val pendingDeepLinkState = mutableStateOf<Pair<String, Long>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ViewerNotificationHelper.ensureChannels(this)
        handleNotifIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            AbotalalViewerTheme(
                primaryHex = uiState.identity.primaryColorHex,
                secondaryHex = uiState.identity.secondaryColorHex,
                accentRedHex = uiState.identity.accentRedHex,
                bgHex = uiState.identity.backgroundColorHex
            ) {
                ViewerAppRoot(
                    uiState = uiState,
                    viewModel = viewModel,
                    pendingDeepLink = pendingDeepLinkState.value,
                    onConsumeDeepLink = { pendingDeepLinkState.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotifIntent(intent)
    }

    private fun handleNotifIntent(intent: Intent?) {
        if (intent == null) return
        val type = intent.getStringExtra(ViewerNotificationHelper.EXTRA_CONTENT_TYPE).orEmpty()
        val id = intent.getLongExtra(ViewerNotificationHelper.EXTRA_CONTENT_ID, 0L)
        val openList = intent.getBooleanExtra(ViewerNotificationHelper.EXTRA_OPEN_NOTIFS, false)
        if (type.isNotBlank() && id > 0L) {
            pendingDeepLinkState.value = type to id
        } else if (openList) {
            pendingDeepLinkState.value = "NOTIFS" to 0L
        }
    }
}

@Composable
private fun ViewerAppRoot(
    uiState: ViewerUiState,
    viewModel: ViewerViewModel,
    pendingDeepLink: Pair<String, Long>?,
    onConsumeDeepLink: () -> Unit
) {
    val ctx = LocalContext.current
    var portalRoute by remember { mutableStateOf(PortalRoute.PORTAL) }
    var currentTab by remember { mutableStateOf(LoungeTab.HOME) }
    var selectedCategory by remember { mutableStateOf<CategoryDto?>(null) }
    var activeSeriesId by remember { mutableStateOf<Long?>(null) }
    var activePlayable by remember { mutableStateOf<PlayableItem?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(uiState.toastMessage) {
        val msg = uiState.toastMessage
        if (!msg.isNullOrBlank()) {
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    LaunchedEffect(uiState.pendingOpenPlayable) {
        val playable = uiState.pendingOpenPlayable
        if (playable != null) {
            activePlayable = playable
            viewModel.consumePendingPlayable()
        }
    }

    LaunchedEffect(pendingDeepLink, uiState.stage) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        if (uiState.stage == ConnectionStage.CONNECTED_PORTAL) {
            portalRoute = PortalRoute.LOUNGE
            when (link.first.uppercase()) {
                "NOTIFS" -> currentTab = LoungeTab.NOTIFS_FAV
                "SERIES" -> {
                    activeSeriesId = link.second
                    viewModel.loadSeriesDetails(link.second)
                }
                "MOVIE" -> {
                    uiState.movies.firstOrNull { it.id == link.second }?.let { mov ->
                        viewModel.requestPlayContent(mov.title, "MOVIE", mov.id, mov.videoPath, mov.videoUrl, mov.sourceType, mov.subtitlePath, mov.categoryId)
                    }
                }
                else -> currentTab = LoungeTab.NOTIFS_FAV
            }
            onConsumeDeepLink()
        }
    }

    if (uiState.redeemPromptNeeded) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { viewModel.dismissRedeemPrompt() },
            containerColor = DeepNavyCard,
            titleContentColor = RoyalGoldBright,
            textContentColor = CrispWhite,
            title = { Text("محتوى خاص بالمشتركين") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("يتطلب هذا المحتوى حساب مشترك مفعل أو إدخال كود اشتراك.")
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("كود التفعيل") },
                        singleLine = true,
                        colors = viewerDarkFieldColors()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.redeemSubscriptionCode(code) },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                ) { Text("تفعيل الآن") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissRedeemPrompt() }) { Text("إلغاء", color = SoftSilver) }
            }
        )
    }

    when (uiState.stage) {
        ConnectionStage.SPLASH_DISCOVERING -> {
            SplashDiscoveryScreen(
                uiState = uiState,
                onManualSetupClick = { viewModel.openServerSetup() }
            )
        }
        ConnectionStage.SERVER_SETUP_REQUIRED -> {
            ServerSetupScreen(
                uiState = uiState,
                onRetryAutoDiscovery = { viewModel.startAutoDiscoveryAndSplash() },
                onConnectManual = { raw ->
                    portalRoute = PortalRoute.PORTAL
                    viewModel.connectManualServer(raw)
                },
                onBackToPortalIfConnected = if (uiState.baseUrl.isNotBlank() && uiState.viewer != null) {
                    { viewModel.connectManualServer(uiState.baseUrl) }
                } else null
            )
        }
        ConnectionStage.CONNECTED_PORTAL -> {
            if (activePlayable != null) {
                val curPlayable = activePlayable!!
                ViewerPlayerScreen(
                    item = curPlayable,
                    onProgressReport = { pos, dur, delta, st ->
                        viewModel.reportWatchProgress(curPlayable, pos, dur, delta, st)
                    },
                    onPlayNext = { nextItem -> activePlayable = nextItem },
                    onBack = { activePlayable = null }
                )
                return
            }

            when (portalRoute) {
                PortalRoute.PORTAL -> {
                    WelcomePortalScreen(
                        uiState = uiState,
                        onEnterLounge = {
                            viewModel.enterAsGuestAndLoad {
                                currentTab = LoungeTab.HOME
                                portalRoute = PortalRoute.LOUNGE
                            }
                        },
                        onOpenLogin = {
                            viewModel.clearAuthMessages()
                            portalRoute = PortalRoute.LOGIN
                        },
                        onOpenSubscribe = {
                            viewModel.clearAuthMessages()
                            portalRoute = PortalRoute.REGISTER
                        },
                        onChangeServer = { viewModel.openServerSetup() }
                    )
                }
                PortalRoute.LOGIN -> {
                    SubscriberLoginScreen(
                        uiState = uiState,
                        onLogin = { phone, pass ->
                            viewModel.loginSubscriber(phone, pass) {
                                currentTab = LoungeTab.HOME
                                portalRoute = PortalRoute.LOUNGE
                            }
                        },
                        onGoToRegister = {
                            viewModel.clearAuthMessages()
                            portalRoute = PortalRoute.REGISTER
                        },
                        onBack = { portalRoute = PortalRoute.PORTAL }
                    )
                }
                PortalRoute.REGISTER -> {
                    SubscriptionRegisterScreen(
                        uiState = uiState,
                        onRegister = { name, phone, pass -> viewModel.registerSubscriber(name, phone, pass) },
                        onCheckApprovalNow = {
                            viewModel.checkApprovalNow {
                                currentTab = LoungeTab.HOME
                                portalRoute = PortalRoute.LOUNGE
                            }
                        },
                        onEnterLoungeAfterApproval = {
                            viewModel.refreshLoungeData()
                            currentTab = LoungeTab.HOME
                            portalRoute = PortalRoute.LOUNGE
                        },
                        onBack = { portalRoute = PortalRoute.PORTAL }
                    )
                }
                PortalRoute.LOUNGE -> {
                    val activeSeries = uiState.selectedSeriesDetail?.takeIf { activeSeriesId != null && it.series.id == activeSeriesId }
                    if (activeSeries != null) {
                        ViewerLuxuryBackground {
                            SeriesDetailScreen(
                                details = activeSeries,
                                uiState = uiState,
                                onBack = { activeSeriesId = null },
                                onToggleFavorite = { sid, title -> viewModel.toggleFavorite("SERIES", sid, title) },
                                onPlayEpisode = { ep, nextEp ->
                                    val nextPlayable = nextEp?.let {
                                        PlayableItem(
                                            title = "${activeSeries.series.title} - الحلقة ${it.episodeNumber}",
                                            contentType = "EPISODE",
                                            contentId = it.id,
                                            streamUrl = com.abotalaltv.viewer.network.LoungeApiClient.buildStreamUrl(
                                                uiState.baseUrl, "EPISODE", it.id, uiState.viewer?.sessionToken.orEmpty()
                                            ),
                                            sourceType = it.sourceType
                                        )
                                    }
                                    viewModel.requestPlayContent(
                                        title = "${activeSeries.series.title} - ح${ep.episodeNumber}: ${ep.title}",
                                        contentType = "EPISODE",
                                        contentId = ep.id,
                                        localFilePath = ep.videoPath,
                                        remoteUrl = ep.videoUrl,
                                        sourceType = ep.sourceType,
                                        subtitlePath = ep.subtitlePath,
                                        categoryId = activeSeries.series.categoryId,
                                        subCategory = activeSeries.series.subCategory,
                                        nextEpisode = nextPlayable
                                    )
                                }
                            )
                        }
                        return
                    }

                    if (selectedCategory != null) {
                        val cat = selectedCategory!!
                        ViewerLuxuryBackground {
                            CategoryBrowseScreen(
                                category = cat,
                                uiState = uiState,
                                onBack = { selectedCategory = null },
                                onOpenSeries = { ser ->
                                    activeSeriesId = ser.id
                                    viewModel.loadSeriesDetails(ser.id, ser.title, ser.subCategory)
                                },
                                onPlayMovie = { mov ->
                                    viewModel.requestPlayContent(mov.title, "MOVIE", mov.id, mov.videoPath, mov.videoUrl, mov.sourceType, mov.subtitlePath, mov.categoryId, subCategory = mov.subCategory)
                                },
                                onPlayProgram = { pr ->
                                    viewModel.requestPlayContent(pr.title, "PROGRAM", pr.id, pr.videoPath, pr.videoUrl, pr.sourceType, categoryId = pr.categoryId)
                                },
                                onPlayChannel = { ch ->
                                    viewModel.requestPlayContent(ch.name, "CHANNEL", ch.id, "", ch.streamUrl, ch.sourceType, categoryId = ch.categoryId)
                                },
                                onPlayAudio = { au ->
                                    viewModel.requestPlayContent(au.title, "AUDIO", au.id, au.audioPath, au.audioUrl, au.sourceType, categoryId = au.categoryId)
                                },
                                onDownloadBook = { b -> viewModel.downloadBookFile(b) },
                                onDownloadApp = { a -> viewModel.downloadAppFile(a) }
                            )
                        }
                        return
                    }

                    Scaffold(
                        containerColor = DeepNavyVoid,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            NavigationBar(
                                containerColor = RoyalBlueDeep,
                                contentColor = CrispWhite,
                                tonalElevation = 8.dp
                            ) {
                                LoungeTab.entries.forEach { tab ->
                                    val icon = when (tab) {
                                        LoungeTab.HOME -> Icons.Default.Home
                                        LoungeTab.CATEGORIES -> Icons.Default.GridView
                                        LoungeTab.SEARCH -> Icons.Default.Search
                                        LoungeTab.NOTIFS_FAV -> Icons.Default.Notifications
                                        LoungeTab.ACCOUNT -> Icons.Default.Person
                                    }
                                    NavigationBarItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = { Icon(icon, contentDescription = tab.label) },
                                        label = { Text(tab.label, maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = CrispWhite,
                                            selectedTextColor = RoyalGoldBright,
                                            indicatorColor = CinemaRed,
                                            unselectedIconColor = SoftSilver,
                                            unselectedTextColor = SoftSilver
                                        )
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        ViewerLuxuryBackground {
                            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                                when (currentTab) {
                                    LoungeTab.HOME -> LoungeHomeScreen(
                                        uiState = uiState,
                                        onOpenSearch = { currentTab = LoungeTab.SEARCH },
                                        onOpenNotifications = { currentTab = LoungeTab.NOTIFS_FAV },
                                        onDismissBannerNotif = { id -> viewModel.dismissBannerNotification(id) },
                                        onTapNotification = { notif ->
                                            if (notif.targetContentType == "SERIES" && notif.targetContentId > 0) {
                                                activeSeriesId = notif.targetContentId
                                                viewModel.loadSeriesDetails(notif.targetContentId, notif.title)
                                            } else if (notif.targetContentType == "MOVIE" && notif.targetContentId > 0) {
                                                uiState.movies.firstOrNull { it.id == notif.targetContentId }?.let { mov ->
                                                    viewModel.requestPlayContent(mov.title, "MOVIE", mov.id, mov.videoPath, mov.videoUrl, mov.sourceType, mov.subtitlePath, mov.categoryId)
                                                }
                                            } else {
                                                currentTab = LoungeTab.NOTIFS_FAV
                                            }
                                        },
                                        onOpenCategory = { cat ->
                                            viewModel.trackBehavior("SECTION_OPEN", categoryId = cat.id, categoryTitle = cat.title)
                                            selectedCategory = cat
                                        },
                                        onOpenSeries = { ser ->
                                            activeSeriesId = ser.id
                                            viewModel.loadSeriesDetails(ser.id, ser.title, ser.subCategory)
                                        },
                                        onPlayRecentEpisode = { rec ->
                                            val ep = rec.episode
                                            viewModel.requestPlayContent(
                                                title = "${rec.seriesTitle} - ح${ep.episodeNumber}: ${ep.title}",
                                                contentType = "EPISODE",
                                                contentId = ep.id,
                                                localFilePath = ep.videoPath,
                                                remoteUrl = ep.videoUrl,
                                                sourceType = ep.sourceType,
                                                subtitlePath = ep.subtitlePath,
                                                subCategory = rec.seriesSubCategory
                                            )
                                        },
                                        onPlayMovie = { mov ->
                                            viewModel.requestPlayContent(mov.title, "MOVIE", mov.id, mov.videoPath, mov.videoUrl, mov.sourceType, mov.subtitlePath, mov.categoryId, subCategory = mov.subCategory)
                                        },
                                        onPlayChannel = { ch ->
                                            viewModel.requestPlayContent(ch.name, "CHANNEL", ch.id, "", ch.streamUrl, ch.sourceType, categoryId = ch.categoryId)
                                        },
                                        onHeroSlideAction = { slide ->
                                            if (slide.contentType == "SERIES" && slide.contentId > 0) {
                                                activeSeriesId = slide.contentId
                                                viewModel.loadSeriesDetails(slide.contentId, slide.title)
                                            } else if (slide.contentType == "MOVIE" && slide.contentId > 0) {
                                                uiState.movies.firstOrNull { it.id == slide.contentId }?.let { mov ->
                                                    viewModel.requestPlayContent(mov.title, "MOVIE", mov.id, mov.videoPath, mov.videoUrl, mov.sourceType, mov.subtitlePath, mov.categoryId)
                                                }
                                            }
                                        }
                                    )
                                    LoungeTab.CATEGORIES -> CategoriesDirectoryScreen(
                                        uiState = uiState,
                                        onOpenCategory = { cat ->
                                            viewModel.trackBehavior("SECTION_OPEN", categoryId = cat.id, categoryTitle = cat.title)
                                            selectedCategory = cat
                                        }
                                    )
                                    LoungeTab.SEARCH -> SearchScreen(
                                        uiState = uiState,
                                        onSearch = { q, sec, tr, onlyNew -> viewModel.searchContent(q, sec, tr, onlyNew) },
                                        onOpenSeries = { ser ->
                                            activeSeriesId = ser.id
                                            viewModel.loadSeriesDetails(ser.id, ser.title, ser.subCategory)
                                        },
                                        onPlayMovie = { mov ->
                                            viewModel.requestPlayContent(mov.title, "MOVIE", mov.id, mov.videoPath, mov.videoUrl, mov.sourceType, mov.subtitlePath, mov.categoryId)
                                        },
                                        onPlayProgram = { pr ->
                                            viewModel.requestPlayContent(pr.title, "PROGRAM", pr.id, pr.videoPath, pr.videoUrl, pr.sourceType, categoryId = pr.categoryId)
                                        }
                                    )
                                    LoungeTab.NOTIFS_FAV -> NotificationsAndFavoritesScreen(
                                        uiState = uiState,
                                        onTapNotification = { notif ->
                                            if (notif.targetContentType == "SERIES" && notif.targetContentId > 0) {
                                                activeSeriesId = notif.targetContentId
                                                viewModel.loadSeriesDetails(notif.targetContentId, notif.title)
                                            } else if (notif.targetContentType == "MOVIE" && notif.targetContentId > 0) {
                                                uiState.movies.firstOrNull { it.id == notif.targetContentId }?.let { mov ->
                                                    viewModel.requestPlayContent(mov.title, "MOVIE", mov.id, mov.videoPath, mov.videoUrl, mov.sourceType, mov.subtitlePath, mov.categoryId)
                                                }
                                            }
                                        },
                                        onOpenSeries = { ser ->
                                            activeSeriesId = ser.id
                                            viewModel.loadSeriesDetails(ser.id, ser.title, ser.subCategory)
                                        }
                                    )
                                    LoungeTab.ACCOUNT -> AccountAndChatScreen(
                                        uiState = uiState,
                                        onRedeemCode = { code -> viewModel.redeemSubscriptionCode(code) },
                                        onSendChat = { msg -> viewModel.sendChatMessage(msg) },
                                        onOpenLogin = {
                                            viewModel.clearAuthMessages()
                                            portalRoute = PortalRoute.LOGIN
                                        },
                                        onOpenSubscribe = {
                                            viewModel.clearAuthMessages()
                                            portalRoute = PortalRoute.REGISTER
                                        },
                                        onSwitchServer = { viewModel.openServerSetup() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
