package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.*
import com.example.data.model.HeroSliderConfig
import com.example.data.model.ServerRuntimeStatus
import com.example.data.model.ServerSettingsConfig
import com.example.media.StorageStats
import com.example.network.DeviceMemoryInfo
import com.example.network.NetworkStatusInfo
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.util.formatBytes
import com.example.ui.util.formatDurationSeconds
import com.example.ui.util.formatSpeed
import com.example.ui.util.formatTimestamp
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    serverStatus: ServerRuntimeStatus,
    serverSettings: ServerSettingsConfig,
    networkInfo: NetworkStatusInfo,
    memoryInfo: DeviceMemoryInfo,
    storageStats: StorageStats,
    activeSessions: List<ViewerSessionEntity>,
    viewers: List<ViewerEntity>,
    series: List<SeriesEntity>,
    recentEpisodes: List<EpisodeEntity>,
    statistics: List<StatisticsEntity>,
    unreadMessages: Int,
    notifications: List<NotificationEntity>,
    activityLogs: List<ActivityLogEntity>,
    heroSlides: List<HeroSlideEntity> = emptyList(),
    sliderConfig: HeroSliderConfig = HeroSliderConfig(),
    resolveLocalFile: (String) -> File?,
    onStartServer: () -> Unit,
    onStopServer: () -> Unit,
    onRestartServer: () -> Unit,
    onOpenInBrowser: () -> Unit = {},
    onUpdateEndpoint: (String, Int, String) -> Unit,
    onResetEndpoint: () -> Unit,
    onCopyUrl: (String) -> Unit,
    onOpenSeries: (Long) -> Unit,
    onNavigate: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val watchingNowCount = activeSessions.count { it.playbackState == "WATCHING" }
    val totalViews = statistics.sumOf { it.totalViews }
    val activeNotifsCount = notifications.count { it.isActive }
    val latestSeries = remember(series) { series.maxByOrNull { it.createdAt } }
    var carouselPage by remember { mutableIntStateOf(0) }
    var showEndpointDialog by remember { mutableStateOf(false) }

    val uptimeLabel = remember(serverStatus.isRunning, serverStatus.startedAtMillis) {
        if (serverStatus.isRunning && serverStatus.startedAtMillis > 0L) {
            val sec = ((System.currentTimeMillis() - serverStatus.startedAtMillis) / 1000L).coerceAtLeast(1L)
            formatDurationSeconds(sec)
        } else {
            "24 / 7"
        }
    }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Wave Header matching Screenshot 2
            AbotalalWaveHeader(
                subtitle = "إدارة وبث الإستراحة العملاقة",
                isServerLive = serverStatus.isRunning,
                onSearch = { onNavigate("search") },
                onSettings = { onNavigate("settings") }
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Featured Carousel Banner controlled via HeroSliderConfig & HeroSlideEntity
                item {
                    data class DashSlideData(
                        val title: String,
                        val subtitle: String,
                        val badge: String,
                        val buttonLabel: String,
                        val localImagePath: String,
                        val fallbackRes: Int,
                        val targetSeriesId: Long = 0L,
                        val navKey: String = "content"
                    )

                    val manualActive = remember(heroSlides) {
                        heroSlides.filter { it.isActive }.sortedBy { it.sortOrder }.map { s ->
                            DashSlideData(
                                title = s.title,
                                subtitle = s.subtitle.ifBlank { if (s.slideType == "AD") "إعلان مميز" else "عرض مميز" },
                                badge = s.badgeText.ifBlank { if (s.slideType == "AD") "إعلان" else "مميز" },
                                buttonLabel = s.buttonText.ifBlank { "مشاهدة الآن" },
                                localImagePath = s.imagePath,
                                fallbackRes = R.drawable.img_hero_lounge,
                                targetSeriesId = if (s.contentType == "SERIES") s.contentId else 0L,
                                navKey = when (s.contentType) {
                                    "LIVE" -> "live_tv"
                                    else -> "content"
                                }
                            )
                        }
                    }

                    val autoSlides = remember(serverStatus, latestSeries, recentEpisodes, sliderConfig.maxAutoSlides) {
                        val base = mutableListOf<DashSlideData>()
                        base += DashSlideData(
                            title = "مشاهدة ممتعة مع ABOTALAL TV",
                            subtitle = if (serverStatus.isRunning) "البث المحلي نشط الآن على ${serverStatus.loungeUrl}" else "اضغط تشغيل لفتح بوابة المشاهدة لعملاء Wi-Fi",
                            badge = "الاستراحة الذكية",
                            buttonLabel = "تصفح الاستراحة",
                            localImagePath = "",
                            fallbackRes = R.drawable.img_hero_lounge,
                            navKey = "content"
                        )
                        if (latestSeries != null) {
                            base += DashSlideData(
                                title = "أحدث مسلسل: ${latestSeries.title}",
                                subtitle = "${latestSeries.subCategory} • ${latestSeries.translationType} • ${latestSeries.releaseYear}",
                                badge = "مضاف حديثاً",
                                buttonLabel = "عرض المسلسل",
                                localImagePath = latestSeries.coverPath.ifBlank { latestSeries.posterPath },
                                fallbackRes = R.drawable.img_ramadan_decor,
                                targetSeriesId = latestSeries.id
                            )
                        }
                        base += DashSlideData(
                            title = "قسم الحلقات الجديدة المضافة (${recentEpisodes.size})",
                            subtitle = "تحديث فوري للحلقات وإشعارات تلقائية لجميع المتصلين",
                            badge = "تحديث مباشر",
                            buttonLabel = "عرض الحلقات",
                            localImagePath = "",
                            fallbackRes = R.drawable.img_hero_lounge,
                            navKey = "new_episodes"
                        )
                        base.take(sliderConfig.maxAutoSlides.coerceIn(1, 10))
                    }

                    val slides = remember(sliderConfig.mode, manualActive, autoSlides) {
                        when (sliderConfig.mode) {
                            "MANUAL" -> manualActive.ifEmpty { autoSlides }
                            "AUTO_NEW" -> autoSlides
                            else -> (manualActive + autoSlides).ifEmpty { autoSlides }
                        }
                    }

                    LaunchedEffect(slides.size, sliderConfig.autoSlideSec) {
                        if (slides.size > 1) {
                            while (true) {
                                delay((sliderConfig.autoSlideSec.coerceIn(2, 30)) * 1000L)
                                carouselPage = (carouselPage + 1) % slides.size
                            }
                        }
                    }

                    val activeSlide = slides[carouselPage.coerceIn(0, slides.lastIndex)]

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = DeepNavyCard,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .clickable {
                                if (activeSlide.targetSeriesId > 0L) onOpenSeries(activeSlide.targetSeriesId)
                                else onNavigate(activeSlide.navKey)
                            }
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (activeSlide.localImagePath.isNotBlank()) {
                                ContentPosterImage(
                                    relativePath = activeSlide.localImagePath,
                                    contentDescription = activeSlide.title,
                                    resolveLocalFile = resolveLocalFile,
                                    fallbackDrawable = activeSlide.fallbackRes,
                                    cornerRadius = 0.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = activeSlide.fallbackRes),
                                    contentDescription = activeSlide.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                    alpha = 0.56f
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(RoyalBlueDeep.copy(alpha = 0.92f), DeepNavyVoid.copy(alpha = 0.45f))
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusPillBadge(activeSlide.badge, CinemaRed)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = activeSlide.title,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = CrispWhite,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 2
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = activeSlide.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = RoyalGoldBright,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = CinemaRed
                                    ) {
                                        Text(
                                            text = activeSlide.buttonLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrispWhite,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        slides.indices.forEach { idx ->
                                            Box(
                                                modifier = Modifier
                                                    .padding(horizontal = 3.dp)
                                                    .size(if (idx == carouselPage) 10.dp else 7.dp)
                                                    .clip(CircleShape)
                                                    .background(if (idx == carouselPage) CinemaRed else CrispWhite.copy(alpha = 0.7f))
                                                    .clickable { carouselPage = idx }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3 Prominent Square Quick Cards matching Screenshot 2
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardHeroSquareTile(
                            title = "بث مباشر",
                            icon = Icons.Default.Sensors,
                            isBlueCard = true,
                            onClick = { onNavigate("live_tv") },
                            modifier = Modifier.weight(1f).testTag("tile_live_tv")
                        )
                        DashboardHeroSquareTile(
                            title = "أفلام ومسلسلات",
                            icon = Icons.Default.MovieFilter,
                            isBlueCard = false,
                            onClick = { onNavigate("content") },
                            modifier = Modifier.weight(1f).testTag("tile_movies_series")
                        )
                        DashboardHeroSquareTile(
                            title = "برامج تلفزيونية",
                            icon = Icons.Default.Tv,
                            isBlueCard = true,
                            onClick = { onNavigate("tv_programs") },
                            modifier = Modifier.weight(1f).testTag("tile_tv_programs")
                        )
                    }
                }

                // Server Control & Full IP / Lounge Link Management Bar
                item {
                    LightCleanCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = RoyalBlue.copy(alpha = 0.3f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RoyalBlue.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.WifiTethering, contentDescription = null, tint = RoyalBlue)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "رابط دخول العملاء والتحكم بالـ IP",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkMuted,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = serverStatus.loungeUrl,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = RoyalBlueDeep,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "IP: ${serverStatus.localIp} | المنفذ: ${serverSettings.httpPort}${if (serverSettings.customHostIp.isNotBlank() || serverSettings.customLoungeAlias.isNotBlank()) " (مخصّص)" else " (تلقائي)"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkMuted
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(serverStatus.loungeUrl))
                                    onCopyUrl(serverStatus.loungeUrl)
                                },
                                modifier = Modifier.testTag("copy_lounge_url")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "نسخ الرابط", tint = RoyalBlue)
                            }
                            IconButton(
                                onClick = { showEndpointDialog = true },
                                modifier = Modifier.testTag("edit_ip_url_btn")
                            ) {
                                Icon(Icons.Default.EditLocationAlt, contentDescription = "تعديل أو حذف IP/الرابط", tint = CinemaRed)
                            }
                        }

                        if (!serverStatus.lastError.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(serverStatus.lastError, color = CinemaRed, style = MaterialTheme.typography.bodySmall)
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onStartServer,
                                enabled = !serverStatus.isRunning && !serverStatus.isStarting,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(46.dp).testTag("start_server_btn")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("تشغيل", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = onStopServer,
                                enabled = serverStatus.isRunning,
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(46.dp).testTag("stop_server_btn")
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("إيقاف", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onRestartServer,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, RoyalBlue),
                                modifier = Modifier.weight(1f).height(46.dp).testTag("restart_server_btn")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("إعادة", color = RoyalBlue, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = onOpenInBrowser,
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBlueDeep),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp).testTag("open_in_browser_btn")
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, tint = RoyalGoldBright)
                            Spacer(Modifier.width(8.dp))
                            Text("فتح الاستراحة في المتصفح", color = CrispWhite, fontWeight = FontWeight.Black)
                        }
                    }
                }

                // 2 Wide Action Rows matching Screenshot 2
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardWideActionCard(
                            title = "إعدادات البث",
                            subtitle = "خيارات التشغيل والتحكم",
                            icon = Icons.Default.Tune,
                            iconTint = CinemaRed,
                            onClick = { onNavigate("quick_controls") },
                            modifier = Modifier.weight(1f).testTag("dash_quick_controls_card")
                        )
                        DashboardWideActionCard(
                            title = "المستخدمون الآن",
                            subtitle = "${activeSessions.size} متصل (${viewers.size} مسجل)",
                            icon = Icons.Default.Groups,
                            iconTint = RoyalBlue,
                            onClick = { onNavigate("viewers") },
                            modifier = Modifier.weight(1f).testTag("dash_viewers_card")
                        )
                    }
                }

                // 3 Blue-Header Status Cards matching Screenshot 2
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DashboardBlueHeaderStatCard(
                            header = "مدة التشغيل",
                            headerIcon = Icons.Default.Schedule,
                            mainValue = uptimeLabel,
                            subValue = if (serverStatus.isRunning) "بث مستمر" else "جاهز للتشغيل",
                            accentColor = CinemaRed,
                            modifier = Modifier.weight(1f)
                        )
                        DashboardBlueHeaderStatCard(
                            header = "إحصائيات البث",
                            headerIcon = Icons.Default.Equalizer,
                            mainValue = "$totalViews مشاهدة",
                            subValue = formatSpeed(serverStatus.transferSpeedBytesPerSec),
                            accentColor = RoyalBlue,
                            modifier = Modifier.weight(1f)
                        )
                        DashboardBlueHeaderStatCard(
                            header = "حالة الشبكة",
                            headerIcon = Icons.Default.Wifi,
                            mainValue = if (networkInfo.isWifiOrHotspotUp) "متصلة ومفعلة" else "غير متصلة",
                            subValue = "عبر الواي فاي",
                            valueColor = if (networkInfo.isWifiOrHotspotUp) EmeraldSuccess else CinemaRed,
                            accentColor = EmeraldSuccess,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Royal Blue & Red Curved Strip matching Screenshot 2
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = RoyalBlueDeep,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate("content") }
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val path = Path().apply {
                                    moveTo(0f, size.height)
                                    lineTo(size.width * 0.25f, size.height)
                                    quadraticTo(size.width * 0.14f, size.height * 0.45f, 0f, 0f)
                                    close()
                                }
                                drawPath(path, CinemaRed)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(26.dp))
                                Text(
                                    text = "استمتع بأفضل محتوى ترفيهي على الإطلاق",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CrispWhite,
                                    fontWeight = FontWeight.Black,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CrispWhite)
                            }
                        }
                    }
                }

                // Latest Added Series Spotlight (Requested explicitly)
                if (latestSeries != null) {
                    item {
                        LightCleanCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = RoyalBlue.copy(alpha = 0.35f),
                            onClick = { onOpenSeries(latestSeries.id) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ContentPosterImage(
                                    relativePath = latestSeries.posterPath,
                                    contentDescription = latestSeries.title,
                                    resolveLocalFile = resolveLocalFile,
                                    modifier = Modifier.size(width = 70.dp, height = 94.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPillBadge("آخر مسلسل تم إضافته", CinemaRed)
                                        StatusPillBadge(latestSeries.translationType, RoyalBlue)
                                        if (latestSeries.isNew) StatusPillBadge("جديد", EmeraldSuccess)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = latestSeries.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = InkDark,
                                        fontWeight = FontWeight.Black
                                    )
                                    Text(
                                        text = "${latestSeries.subCategory} • ${latestSeries.releaseYear} • ${latestSeries.seasonsCount} مواسم",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkMuted
                                    )
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "فتح", tint = RoyalBlue)
                            }
                        }
                    }
                }

                // Live System Resources + Messages & Notifications Cards
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LightCleanCard(
                            modifier = Modifier.weight(1f).testTag("dash_chat_card"),
                            borderColor = if (unreadMessages > 0) CinemaRed else IceBorder,
                            onClick = { onNavigate("chat") }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = RoyalBlue)
                                Spacer(Modifier.width(6.dp))
                                Text("رسائل العملاء", style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (unreadMessages > 0) "$unreadMessages رسالة غير مقروءة" else "فتح الدردشة المباشرة",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (unreadMessages > 0) CinemaRed else InkMuted
                            )
                        }
                        LightCleanCard(
                            modifier = Modifier.weight(1f).testTag("dash_notif_card"),
                            onClick = { onNavigate("notifications") }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = CinemaRed)
                                Spacer(Modifier.width(6.dp))
                                Text("الإشعارات", style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "$activeNotifsCount إشعار نشط • تلقائي: ${if (serverSettings.autoNotifyOnNewContent) "مفعل" else "معطل"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted
                            )
                        }
                    }
                }

                // Hardware Telemetry Row (Real RAM + Storage + Watching Now)
                item {
                    LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("الذاكرة RAM", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                                Text("${memoryInfo.usedRamMb}/${memoryInfo.totalRamMb} MB", style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text("المساحة المتبقية", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                                Text(formatBytes(storageStats.freeDeviceBytes), style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text("يشاهدون حالياً", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                                Text("$watchingNowCount مشاهد", style = MaterialTheme.typography.titleSmall, color = EmeraldSuccess, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }

                // Quick Modules Shortcuts (Preserving ALL existing modules!)
                item {
                    Text(
                        text = "وحدات التحكم والإدارة المتقدمة",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkDark,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(Modifier.height(8.dp))
                    val quickLinks = listOf(
                        Triple("viewer_control", "تطبيق المستخدم", Icons.Default.PhoneAndroid),
                        Triple("live_studio", "استوديو البث", Icons.Default.ScreenShare),
                        Triple("new_episodes", "الحلقات الجديدة", Icons.Default.FiberNew),
                        Triple("subscriptions", "الاشتراكات والأكواد", Icons.Default.ConfirmationNumber),
                        Triple("search", "البحث المتقدم", Icons.Default.Search),
                        Triple("identity", "هوية الاستراحة", Icons.Default.Palette),
                        Triple("occasions", "المناسبات", Icons.Default.AutoAwesome),
                        Triple("files", "مدير الملفات", Icons.Default.FolderOpen),
                        Triple("policy", "MikroTik", Icons.Default.Router),
                        Triple("reports", "التقارير", Icons.Default.BarChart),
                        Triple("settings", "الإعدادات", Icons.Default.Settings),
                        Triple("about", "حول المطور", Icons.Default.VerifiedUser)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        maxItemsInEachRow = 3
                    ) {
                        quickLinks.forEach { (key, label, icon) ->
                            Surface(
                                onClick = { onNavigate(key) },
                                modifier = Modifier.weight(1f).widthIn(min = 104.dp).height(68.dp).testTag("quick_$key"),
                                shape = RoundedCornerShape(14.dp),
                                color = IceCardSurface,
                                border = BorderStroke(1.dp, IceBorder),
                                shadowElevation = 2.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(icon, contentDescription = label, tint = RoyalBlue, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.height(4.dp))
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = InkDark, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                // Recent Real Activity Logs
                item {
                    Text(
                        text = "سجل النشاط الفوري",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkDark,
                        fontWeight = FontWeight.Black
                    )
                }
                if (activityLogs.isEmpty()) {
                    item {
                        LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                            Text("سيظهر هنا سجل النشاط الفعلي فور تشغيل الخادم أو اتصال المشاهدين.", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                        }
                    }
                } else {
                    items(activityLogs.take(6), key = { it.id }) { log ->
                        LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(log.action, style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Bold)
                                Text(formatTimestamp(log.createdAt), style = MaterialTheme.typography.labelSmall, color = InkMuted)
                            }
                            if (log.details.isNotBlank()) {
                                Text(log.details, style = MaterialTheme.typography.bodySmall, color = InkMuted)
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showEndpointDialog) {
        var customIp by remember { mutableStateOf(serverSettings.customHostIp) }
        var portText by remember { mutableStateOf(serverSettings.httpPort.toString()) }
        var customAlias by remember { mutableStateOf(serverSettings.customLoungeAlias) }

        AlertDialog(
            onDismissRequest = { showEndpointDialog = false },
            containerColor = IceCardSurface,
            titleContentColor = InkDark,
            textContentColor = InkDark,
            title = { Text("التحكم الكامل بالـ IP ورابط الاستراحة", fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "IP الشبكة المكتشف تلقائياً: ${networkInfo.localIpv4}",
                        style = MaterialTheme.typography.bodySmall,
                        color = RoyalBlueDeep,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = customIp,
                        onValueChange = { customIp = it },
                        label = { Text("تعديل/تخصيص IP البث (اتركه فارغاً للتلقائي)") },
                        placeholder = { Text(networkInfo.localIpv4) },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { portText = it },
                        label = { Text("منفذ الخادم (Port)") },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customAlias,
                        onValueChange = { customAlias = it },
                        label = { Text("رابط مخصص أو اسم نطاق محلي (مثال: abotalal.tv)") },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateEndpoint(customIp, portText.toIntOrNull() ?: 8080, customAlias)
                        showEndpointDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("حفظ وتطبيق") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        onResetEndpoint()
                        showEndpointDialog = false
                    }) { Text("حذف المخصص", color = CinemaRed) }
                    TextButton(onClick = { showEndpointDialog = false }) { Text("إلغاء", color = RoyalBlueDeep) }
                }
            }
        )
    }
}

@Composable
private fun DashboardHeroSquareTile(
    title: String,
    icon: ImageVector,
    isBlueCard: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardBrush = if (isBlueCard) {
        Brush.verticalGradient(listOf(RoyalBlueBright, RoyalBlueDeep))
    } else {
        Brush.verticalGradient(listOf(CinemaRedSoft, CinemaRedDeep))
    }
    val bottomBadgeColor = if (isBlueCard) CinemaRed else RoyalBlue

    Surface(
        onClick = onClick,
        modifier = modifier
            .height(114.dp)
            .shadow(6.dp, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(cardBrush)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = CrispWhite,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp)
                    .size(44.dp)
            )
            Surface(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = bottomBadgeColor,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = CrispWhite,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardWideActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 76.dp).shadow(4.dp, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = IceCardSurface,
        border = BorderStroke(1.dp, IceBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = InkDark,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(RoyalBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CrispWhite, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun DashboardBlueHeaderStatCard(
    header: String,
    headerIcon: ImageVector,
    mainValue: String,
    subValue: String,
    accentColor: Color,
    valueColor: Color = InkDark,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.shadow(4.dp, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = IceCardSurface,
        border = BorderStroke(1.dp, IceBorder)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(RoyalBlueDeep, RoyalBlue)))
                    .padding(horizontal = 6.dp, vertical = 7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(headerIcon, contentDescription = null, tint = CrispWhite, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispWhite,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = mainValue,
                    style = MaterialTheme.typography.titleSmall,
                    color = valueColor,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subValue,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentColor)
                )
            }
        }
    }
}
