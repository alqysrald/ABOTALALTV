package com.abotalaltv.viewer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.abotalaltv.viewer.R
import com.abotalaltv.viewer.model.*
import com.abotalaltv.viewer.network.LoungeApiClient
import com.abotalaltv.viewer.theme.*
import com.abotalaltv.viewer.ui.components.ViewerEmptyCard
import com.abotalaltv.viewer.ui.components.ViewerGlassCard
import com.abotalaltv.viewer.ui.components.ViewerPillBadge
import com.abotalaltv.viewer.ui.components.formatSecondsLabel
import com.abotalaltv.viewer.viewmodel.ViewerUiState
import kotlinx.coroutines.delay

@Composable
fun LoungeHomeScreen(
    uiState: ViewerUiState,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onDismissBannerNotif: (Long) -> Unit,
    onTapNotification: (NotificationDto) -> Unit,
    onOpenCategory: (CategoryDto) -> Unit,
    onOpenSeries: (SeriesDto) -> Unit,
    onPlayRecentEpisode: (RecentEpisodeDto) -> Unit,
    onPlayMovie: (MovieDto) -> Unit,
    onPlayChannel: (LiveChannelDto) -> Unit,
    onHeroSlideAction: (HeroSlideDto) -> Unit
) {
    val ctx = LocalContext.current
    val token = uiState.viewer?.sessionToken.orEmpty()
    val effectivePrimary = parseColorSafe(uiState.identity.primaryColorHex, RoyalBlueBright)
    val effectiveGold = parseColorSafe(uiState.identity.secondaryColorHex, RoyalGoldBright)
    val effectiveRed = parseColorSafe(uiState.identity.accentRedHex, CinemaRed)

    val computedSlides = remember(uiState.heroSlides, uiState.series, uiState.movies, uiState.sliderConfig) {
        val autoSlides = buildList {
            uiState.series.filter { it.isNew }.take(uiState.sliderConfig.maxAutoSlides).forEach { s ->
                add(
                    HeroSlideDto(
                        id = -s.id,
                        slideType = "CONTENT",
                        contentType = "SERIES",
                        contentId = s.id,
                        title = s.title,
                        subtitle = s.description.ifBlank { "${s.genre} • ${s.releaseYear}" },
                        badgeText = "مسلسل جديد",
                        imagePath = s.coverPath.ifBlank { s.posterPath },
                        buttonText = "عرض الحلقات"
                    )
                )
            }
            uiState.movies.filter { it.isNew }.take(uiState.sliderConfig.maxAutoSlides).forEach { m ->
                add(
                    HeroSlideDto(
                        id = -(10_000L + m.id),
                        slideType = "CONTENT",
                        contentType = "MOVIE",
                        contentId = m.id,
                        title = m.title,
                        subtitle = m.description.ifBlank { "${m.genre} • ${m.qualityLabel}" },
                        badgeText = "فيلم حصري",
                        imagePath = m.coverPath.ifBlank { m.posterPath },
                        buttonText = "مشاهدة الآن"
                    )
                )
            }
        }
        when (uiState.sliderConfig.mode) {
            "AUTO_NEW" -> autoSlides.ifEmpty { uiState.heroSlides }
            "MANUAL" -> uiState.heroSlides
            else -> (uiState.heroSlides + autoSlides).distinctBy { "${it.contentType}_${it.contentId}_${it.title}" }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1) Luxury Dynamic Top Bar
        item {
            Surface(color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(RoyalBlueDeep, effectivePrimary, RoyalBlueDeep)))
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            val logoUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, uiState.identity.logoPath, token)
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.5.dp, effectiveGold, RoundedCornerShape(12.dp))
                                    .background(DeepNavyCard)
                            ) {
                                if (logoUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(ctx).data(logoUrl).crossfade(true).build(),
                                        contentDescription = uiState.loungeName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_viewer_launcher_art),
                                        contentDescription = uiState.loungeName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = uiState.identity.loungeName.ifBlank { uiState.loungeName },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = CrispWhite,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = uiState.identity.subtitle.ifBlank { "استراحة المشاهدين عبر Wi-Fi" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = effectiveGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = onOpenSearch,
                                modifier = Modifier.testTag("home_search_btn")
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "بحث", tint = CrispWhite)
                            }
                            BadgedBox(
                                badge = {
                                    val cnt = uiState.notifications.size
                                    if (cnt > 0) {
                                        Badge(containerColor = effectiveRed) {
                                            Text(cnt.toString(), color = CrispWhite, fontSize = 10.sp)
                                        }
                                    }
                                }
                            ) {
                                IconButton(
                                    onClick = onOpenNotifications,
                                    modifier = Modifier.testTag("home_notifications_btn")
                                ) {
                                    Icon(Icons.Default.Notifications, contentDescription = "الإشعارات", tint = effectiveGold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2) Dismissible Live Notification Toast Banner
        item {
            val activeNotif = uiState.activeBannerNotif
            AnimatedVisibility(visible = activeNotif != null) {
                if (activeNotif != null) {
                    Surface(
                        onClick = { onTapNotification(activeNotif) },
                        shape = RoundedCornerShape(16.dp),
                        color = parseColorSafe(activeNotif.accentColorHex, effectivePrimary).copy(alpha = 0.24f),
                        border = BorderStroke(1.2.dp, effectiveGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .testTag("home_notification_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Campaign, contentDescription = null, tint = effectiveGold)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(activeNotif.title, style = MaterialTheme.typography.titleSmall, color = CrispWhite, fontWeight = FontWeight.Black)
                                Text(activeNotif.body, style = MaterialTheme.typography.bodySmall, color = SoftSilver, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(
                                onClick = { onDismissBannerNotif(activeNotif.id) },
                                modifier = Modifier.size(34.dp).testTag("dismiss_notif_banner_btn")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "إغلاق الإشعار", tint = CrispWhite, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // 3) Occasion Banner (if enabled by Admin)
        if (uiState.occasion.enabled) {
            item {
                val occBg = parseColorSafe(uiState.occasion.ramadanPrimaryHex, Color(0xFF1B4332))
                val occGold = parseColorSafe(uiState.occasion.ramadanGoldHex, RoyalGoldBright)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = occBg,
                    border = BorderStroke(1.5.dp, occGold),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.NightsStay, contentDescription = null, tint = occGold, modifier = Modifier.size(32.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(uiState.occasion.activeOccasionName, style = MaterialTheme.typography.titleMedium, color = occGold, fontWeight = FontWeight.Black)
                            Text(
                                uiState.occasion.greetingText.ifBlank { "مبارك عليكم المناسبة • مشاهدة ممتعة للجميع" },
                                style = MaterialTheme.typography.bodySmall,
                                color = CrispWhite
                            )
                        }
                    }
                }
            }
        }

        // 4) Dynamic Hero Slider
        if (computedSlides.isNotEmpty()) {
            item {
                val pagerState = rememberPagerState(pageCount = { computedSlides.size })
                val autoSec = uiState.sliderConfig.autoSlideSec.coerceIn(2, 30)
                LaunchedEffect(computedSlides.size, autoSec) {
                    while (computedSlides.size > 1) {
                        delay(autoSec * 1000L)
                        val next = (pagerState.currentPage + 1) % computedSlides.size
                        pagerState.animateScrollToPage(next)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        pageSpacing = 12.dp
                    ) { page ->
                        val slide = computedSlides[page]
                        val imgUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, slide.imagePath, token)
                        Surface(
                            onClick = { onHeroSlideAction(slide) },
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.5.dp, effectiveGold.copy(alpha = 0.7f)),
                            shadowElevation = 10.dp,
                            modifier = Modifier.fillMaxWidth().height(212.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize().background(DeepNavyCard)) {
                                if (imgUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(ctx).data(imgUrl).crossfade(true).build(),
                                        contentDescription = slide.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_viewer_portal_bg),
                                        contentDescription = slide.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, DeepNavyVoid.copy(alpha = 0.45f), DeepNavyVoid.copy(alpha = 0.94f))
                                            )
                                        )
                                )
                                if (slide.badgeText.isNotBlank()) {
                                    Surface(
                                        color = effectiveRed,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
                                    ) {
                                        Text(
                                            text = slide.badgeText,
                                            color = CrispWhite,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = slide.title,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = CrispWhite,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (slide.subtitle.isNotBlank()) {
                                            Text(
                                                text = slide.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SoftSilver,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Surface(
                                        color = effectiveRed,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = CrispWhite, modifier = Modifier.size(16.dp))
                                            Text(slide.buttonText.ifBlank { "مشاهدة الآن" }, color = CrispWhite, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (computedSlides.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(computedSlides.size) { idx ->
                                val active = idx == pagerState.currentPage
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 3.dp)
                                        .height(7.dp)
                                        .width(if (active) 20.dp else 7.dp)
                                        .clip(CircleShape)
                                        .background(if (active) effectiveRed else SoftSilver.copy(alpha = 0.4f))
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5) Categories Bar (respects LoungeIconConfig + custom SVG/PNG icons)
        if (uiState.categories.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeaderRow(title = "أقسام الاستراحة", accentColor = effectiveGold)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(uiState.categories.filter { it.isVisible && it.isEnabled }, key = { it.id }) { cat ->
                            val iconUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, cat.customIconPath, token)
                            val radius = (cat.iconRadiusDp.takeIf { it > 0 } ?: uiState.iconConfig.cornerRadiusPx).dp
                            val borderW = (cat.iconBorderWidthDp.takeIf { it >= 0 } ?: uiState.iconConfig.borderWidthPx).dp
                            val borderClr = parseColorSafe(cat.iconBorderColorHex, effectiveGold)
                            val bgClr = parseColorSafe(cat.iconBgColorHex.ifBlank { uiState.iconConfig.bgColorHex }, RoyalBlue)
                            val boxSize = (cat.iconSizeDp.takeIf { it > 28 } ?: uiState.iconConfig.sizePx).coerceIn(36, 68).dp

                            Surface(
                                onClick = { onOpenCategory(cat) },
                                shape = RoundedCornerShape(radius),
                                color = DeepNavyCard,
                                border = BorderStroke(borderW.coerceAtLeast(1.dp), borderClr.copy(alpha = 0.65f)),
                                modifier = Modifier.width(104.dp).testTag("home_category_${cat.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(boxSize)
                                            .clip(RoundedCornerShape(radius))
                                            .background(bgClr),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (iconUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(ctx)
                                                    .data(iconUrl)
                                                    .decoderFactory(SvgDecoder.Factory())
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = cat.title,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.size(boxSize * 0.72f)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = categoryVectorIcon(cat.sectionType, cat.iconKey),
                                                contentDescription = cat.title,
                                                tint = CrispWhite,
                                                modifier = Modifier.size(boxSize * 0.56f)
                                            )
                                        }
                                    }
                                    Text(
                                        text = cat.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CrispWhite,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6) Dynamic Episodes Section (Admin EpisodeDisplayConfig: HORIZONTAL / VERTICAL / GRID)
        if (uiState.newEpisodesEnabled && uiState.recentEpisodes.isNotEmpty()) {
            item {
                SectionHeaderRow(title = "أحدث الحلقات المضافة", accentColor = effectiveRed)
            }
            when (uiState.episodeDisplay.layoutMode) {
                "VERTICAL" -> {
                    items(uiState.recentEpisodes.take(10), key = { "ep_v_${it.episode.id}" }) { rec ->
                        val epFb = com.abotalaltv.viewer.ui.components.resolveFallbackImagePath(uiState.fallbackImages, "EPISODES")
                        RecentEpisodeRowCard(
                            rec = rec,
                            baseUrl = uiState.baseUrl,
                            token = token,
                            fallbackPath = epFb,
                            onClick = { onPlayRecentEpisode(rec) }
                        )
                    }
                }
                "GRID" -> {
                    val cols = uiState.episodeDisplay.columnsCount.coerceIn(2, 4)
                    val rows = uiState.recentEpisodes.take(12).chunked(cols)
                    items(rows) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(uiState.episodeDisplay.spacingPx.coerceIn(6, 20).dp)
                        ) {
                            rowItems.forEach { rec ->
                                val epFb = com.abotalaltv.viewer.ui.components.resolveFallbackImagePath(uiState.fallbackImages, "EPISODES")
                                Box(modifier = Modifier.weight(1f)) {
                                    RecentEpisodePosterCard(
                                        rec = rec,
                                        baseUrl = uiState.baseUrl,
                                        token = token,
                                        fallbackPath = epFb,
                                        cardWidth = null,
                                        cardSize = uiState.episodeDisplay.cardSize,
                                        onClick = { onPlayRecentEpisode(rec) }
                                    )
                                }
                            }
                            repeat(cols - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                else -> {
                    item {
                        val widthDp = when (uiState.episodeDisplay.cardSize) {
                            "SMALL" -> 148.dp
                            "LARGE" -> 220.dp
                            else -> uiState.episodeDisplay.columnWidthPx.coerceIn(150, 260).dp
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(uiState.episodeDisplay.spacingPx.coerceIn(6, 22).dp)
                        ) {
                            items(uiState.recentEpisodes.take(15), key = { "ep_h_${it.episode.id}" }) { rec ->
                                val epFb = com.abotalaltv.viewer.ui.components.resolveFallbackImagePath(uiState.fallbackImages, "EPISODES")
                                RecentEpisodePosterCard(
                                    rec = rec,
                                    baseUrl = uiState.baseUrl,
                                    token = token,
                                    fallbackPath = epFb,
                                    cardWidth = widthDp,
                                    cardSize = uiState.episodeDisplay.cardSize,
                                    onClick = { onPlayRecentEpisode(rec) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7) Latest Series Carousel
        if (uiState.series.isNotEmpty()) {
            item {
                SectionHeaderRow(title = "أحدث المسلسلات", accentColor = effectiveGold)
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.series.take(15), key = { "ser_${it.id}" }) { series ->
                        val fb = com.abotalaltv.viewer.ui.components.resolveFallbackImagePath(uiState.fallbackImages, "SERIES")
                        PosterTileCard(
                            title = series.title,
                            badge = if (series.isNew) "جديد" else "${series.seasonsCount} مواسم",
                            subtitle = series.genre,
                            imageUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, series.posterPath.ifBlank { series.coverPath }.ifBlank { fb }, token),
                            onClick = { onOpenSeries(series) }
                        )
                    }
                }
            }
        }

        // 8) Movies Carousel
        if (uiState.movies.isNotEmpty()) {
            item {
                SectionHeaderRow(title = "الأفلام المختارة", accentColor = effectiveRed)
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.movies.take(15), key = { "mov_${it.id}" }) { movie ->
                        val fb = com.abotalaltv.viewer.ui.components.resolveFallbackImagePath(uiState.fallbackImages, "MOVIES")
                        PosterTileCard(
                            title = movie.title,
                            badge = movie.qualityLabel.ifBlank { "HD" },
                            subtitle = movie.genre,
                            imageUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, movie.posterPath.ifBlank { movie.coverPath }.ifBlank { fb }, token),
                            onClick = { onPlayMovie(movie) }
                        )
                    }
                }
            }
        }

        // 9) Live Channels Quick Row
        val activeChannels = uiState.liveChannels.filter { it.isStreamingEnabled }
        if (activeChannels.isNotEmpty()) {
            item {
                SectionHeaderRow(title = "قنوات البث المباشر", accentColor = EmeraldSuccess)
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(activeChannels, key = { "ch_${it.id}" }) { ch ->
                        ViewerGlassCard(
                            borderColor = CinemaRed.copy(alpha = 0.6f),
                            modifier = Modifier.width(176.dp).clickable { onPlayChannel(ch) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(CinemaRed))
                                Text(ch.name, style = MaterialTheme.typography.titleSmall, color = CrispWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("${ch.categoryGroup} • ${ch.qualityLabel}", style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                        }
                    }
                }
            }
        }

        if (uiState.series.isEmpty() && uiState.movies.isEmpty() && uiState.categories.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                    ViewerEmptyCard(
                        icon = Icons.Default.MovieFilter,
                        title = "لا يوجد محتوى منشور حالياً",
                        subtitle = "بانتظار قيام الإدارة بإضافة المسلسلات والأفلام والأقسام في الاستراحة"
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(title: String, accentColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(accentColor)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = CrispWhite,
            fontWeight = FontWeight.Black
        )
    }
}

@Composable
private fun RecentEpisodePosterCard(
    rec: RecentEpisodeDto,
    baseUrl: String,
    token: String,
    fallbackPath: String = "",
    cardWidth: androidx.compose.ui.unit.Dp?,
    cardSize: String,
    onClick: () -> Unit
) {
    val ctx = LocalContext.current
    val imgUrl = LoungeApiClient.buildAssetUrl(baseUrl, rec.episode.thumbnailPath.ifBlank { rec.seriesPosterPath }.ifBlank { fallbackPath }, token)
    val heightDp = when (cardSize) {
        "SMALL" -> 110.dp
        "LARGE" -> 158.dp
        else -> 130.dp
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = DeepNavyCard,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = if (cardWidth != null) Modifier.width(cardWidth) else Modifier.fillMaxWidth()
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(heightDp).background(DeepNavyElevated)) {
                if (imgUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(ctx).data(imgUrl).crossfade(true).build(),
                        contentDescription = rec.episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, DeepNavyVoid.copy(alpha = 0.85f))))
                )
                Surface(
                    color = CinemaRed,
                    shape = CircleShape,
                    modifier = Modifier.align(Alignment.Center).size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = CrispWhite, modifier = Modifier.size(22.dp))
                    }
                }
                ViewerPillBadge(
                    text = "ح${rec.episode.episodeNumber}",
                    bgColor = RoyalBlue.copy(alpha = 0.9f),
                    textColor = RoyalGoldBright
                )
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(rec.seriesTitle.ifBlank { rec.episode.title }, style = MaterialTheme.typography.titleSmall, color = CrispWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(rec.episode.title, style = MaterialTheme.typography.labelSmall, color = SoftSilver, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun RecentEpisodeRowCard(
    rec: RecentEpisodeDto,
    baseUrl: String,
    token: String,
    fallbackPath: String = "",
    onClick: () -> Unit
) {
    val ctx = LocalContext.current
    val imgUrl = LoungeApiClient.buildAssetUrl(baseUrl, rec.episode.thumbnailPath.ifBlank { rec.seriesPosterPath }.ifBlank { fallbackPath }, token)
    ViewerGlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clickable(onClick = onClick)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier.size(84.dp, 64.dp).clip(RoundedCornerShape(12.dp)).background(DeepNavyElevated),
                contentAlignment = Alignment.Center
            ) {
                if (imgUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(ctx).data(imgUrl).crossfade(true).build(),
                        contentDescription = rec.episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Icon(Icons.Default.PlayCircleFilled, contentDescription = null, tint = CinemaRed, modifier = Modifier.size(30.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(rec.seriesTitle, style = MaterialTheme.typography.labelSmall, color = RoyalGoldBright, maxLines = 1)
                Text("الحلقة ${rec.episode.episodeNumber}: ${rec.episode.title}", style = MaterialTheme.typography.titleSmall, color = CrispWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (rec.episode.durationSec > 0) {
                    Text(formatSecondsLabel(rec.episode.durationSec), style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                }
            }
        }
    }
}

@Composable
fun PosterTileCard(
    title: String,
    badge: String,
    subtitle: String,
    imageUrl: String,
    onClick: () -> Unit
) {
    val ctx = LocalContext.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = DeepNavyCard,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.width(134.dp)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(178.dp).background(DeepNavyElevated)) {
                if (imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(ctx).data(imageUrl).crossfade(true).build(),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.align(Alignment.Center).size(38.dp))
                }
                if (badge.isNotBlank()) {
                    Box(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                        ViewerPillBadge(badge, CinemaRed, CrispWhite)
                    }
                }
            }
            Column(modifier = Modifier.padding(9.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = CrispWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = SoftSilver, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

fun categoryVectorIcon(sectionType: String, iconKey: String): ImageVector = when (sectionType) {
    "SERIES", "ANIME" -> Icons.Default.LiveTv
    "MOVIES" -> Icons.Default.Movie
    "PROGRAMS", "VARIETY_COMEDY" -> Icons.Default.Tv
    "WRESTLING" -> Icons.Default.SportsKabaddi
    "LIVE_TV" -> Icons.Default.Podcasts
    "QURAN", "AUDIO" -> Icons.Default.Headphones
    "APPS" -> Icons.Default.Android
    "BOOKS", "CULTURAL_LIBRARY" -> Icons.AutoMirrored.Filled.LibraryBooks
    else -> when (iconKey) {
        "movie" -> Icons.Default.Movie
        "android" -> Icons.Default.Android
        else -> Icons.Default.Category
    }
}
