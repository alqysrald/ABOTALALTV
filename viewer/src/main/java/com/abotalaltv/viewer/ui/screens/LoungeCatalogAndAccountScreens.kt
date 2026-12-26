package com.abotalaltv.viewer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.abotalaltv.viewer.model.*
import com.abotalaltv.viewer.network.LoungeApiClient
import com.abotalaltv.viewer.theme.*
import com.abotalaltv.viewer.ui.components.*
import com.abotalaltv.viewer.viewmodel.ViewerUiState
import kotlinx.serialization.json.Json

private val APP_SUBCATEGORIES = listOf(
    "الكل",
    "تطبيقات دينية",
    "تطبيقات ثقافية",
    "تطبيقات اجتماعية",
    "تطبيقات تعديل وتصميم",
    "تطبيقات تعليمية",
    "العاب",
    "تطبيقات متنوعه"
)

private val SERIES_TRANSLATIONS = listOf("الكل", "مترجم", "مدبلج", "أصلي")

@Composable
fun CategoriesDirectoryScreen(
    uiState: ViewerUiState,
    onOpenCategory: (CategoryDto) -> Unit
) {
    val visibleCats = remember(uiState.categories) { uiState.categories.filter { it.isVisible && it.isEnabled } }
    Column(modifier = Modifier.fillMaxSize()) {
        ViewerTopWaveHeader(title = "أقسام الاستراحة", subtitle = "${visibleCats.size} قسم متاح للبث والتحميل")
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(visibleCats, key = { it.id }) { cat ->
                ViewerGlassCard(
                    borderColor = RoyalBlueBright.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenCategory(cat) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier.size(50.dp).clip(RoundedCornerShape(14.dp)).background(RoyalBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(categoryVectorIcon(cat.sectionType, cat.iconKey), contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(28.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.title, style = MaterialTheme.typography.titleMedium, color = CrispWhite, fontWeight = FontWeight.Black)
                            if (cat.description.isNotBlank()) {
                                Text(cat.description, style = MaterialTheme.typography.bodySmall, color = SoftSilver, maxLines = 2)
                            }
                        }
                        if (cat.accessType == "PAID") {
                            ViewerPillBadge("VIP", RoyalGold, DeepNavyVoid)
                        }
                        Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = RoyalGoldBright)
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryBrowseScreen(
    category: CategoryDto,
    uiState: ViewerUiState,
    onBack: () -> Unit,
    onOpenSeries: (SeriesDto) -> Unit,
    onPlayMovie: (MovieDto) -> Unit,
    onPlayProgram: (ProgramDto) -> Unit,
    onPlayChannel: (LiveChannelDto) -> Unit,
    onPlayAudio: (AudioFileDto) -> Unit,
    onDownloadBook: (BookDto) -> Unit,
    onDownloadApp: (AndroidAppDto) -> Unit,
    onDownloadMovie: (MovieDto) -> Unit = {},
    onDownloadProgram: (ProgramDto) -> Unit = {},
    onDownloadAudio: (AudioFileDto) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val token = uiState.viewer?.sessionToken.orEmpty()
    var selectedSub by remember(category.id) { mutableStateOf("الكل") }
    var selectedTranslation by remember(category.id) { mutableStateOf("الكل") }

    Column(modifier = Modifier.fillMaxSize()) {
        ViewerTopWaveHeader(title = category.title, subtitle = category.description, onBack = onBack)

        when (category.sectionType) {
            "SERIES", "ANIME" -> {
                val filtered = remember(uiState.series, category.id, selectedTranslation) {
                    uiState.series.filter {
                        (it.categoryId == category.id || (category.sectionType == "SERIES" && it.categoryId == 0L)) &&
                            (selectedTranslation == "الكل" || it.translationType == selectedTranslation)
                    }
                }
                LazyRow(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SERIES_TRANSLATIONS) { tr ->
                        FilterChip(
                            selected = selectedTranslation == tr,
                            onClick = { selectedTranslation = tr },
                            label = { Text(tr) }
                        )
                    }
                }
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (filtered.isEmpty()) {
                        item { ViewerEmptyCard(Icons.Default.LiveTv, "لا توجد مسلسلات", "لم تتم إضافة مسلسلات لهذا القسم بعد") }
                    } else {
                        items(filtered, key = { it.id }) { ser ->
                            val fb = resolveFallbackImagePath(uiState.fallbackImages, "SERIES")
                            MediaSummaryRowCard(
                                title = ser.title,
                                subtitle = "${ser.genre} • ${ser.seasonsCount} مواسم • ${ser.translationType}",
                                badge = if (ser.isNew) "جديد" else "★ ${ser.rating}",
                                imageUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, ser.posterPath.ifBlank { ser.coverPath }.ifBlank { fb }, token),
                                onClick = { onOpenSeries(ser) }
                            )
                        }
                    }
                }
            }
            "MOVIES" -> {
                val filtered = remember(uiState.movies, category.id, selectedTranslation) {
                    uiState.movies.filter {
                        it.categoryId == category.id &&
                            (selectedTranslation == "الكل" || it.translationType == selectedTranslation)
                    }
                }
                LazyRow(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SERIES_TRANSLATIONS) { tr ->
                        FilterChip(selected = selectedTranslation == tr, onClick = { selectedTranslation = tr }, label = { Text(tr) })
                    }
                }
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (filtered.isEmpty()) {
                        item { ViewerEmptyCard(Icons.Default.Movie, "لا توجد أفلام", "لا توجد أفلام متاحة حالياً") }
                    } else {
                        items(filtered, key = { it.id }) { mov ->
                            val fb = resolveFallbackImagePath(uiState.fallbackImages, "MOVIES")
                            val (showDl, isPaidDl) = canShowViewerDownloadButton(
                                uiState.downloadsGlobalEnabled, uiState.downloadsDefaultMode,
                                mov.downloadEnabled, mov.downloadAccessType, mov.videoPath.isNotBlank()
                            )
                            MediaSummaryRowCard(
                                title = mov.title,
                                subtitle = "${mov.genre} • ${mov.releaseYear} • ${mov.qualityLabel}",
                                badge = if (mov.accessType == "PAID") "VIP" else "مشاهدة",
                                imageUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, mov.posterPath.ifBlank { mov.coverPath }.ifBlank { fb }, token),
                                showDownload = showDl,
                                isPaidDownload = isPaidDl,
                                onDownload = { onDownloadMovie(mov) },
                                onClick = { onPlayMovie(mov) }
                            )
                        }
                    }
                }
            }
            "PROGRAMS", "WRESTLING", "VARIETY_COMEDY" -> {
                val filtered = remember(uiState.programs, category.id) { uiState.programs.filter { it.categoryId == category.id } }
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (filtered.isEmpty()) {
                        item { ViewerEmptyCard(Icons.Default.Tv, "لا توجد برامج", "لا توجد عناصر مضافة في هذا القسم") }
                    } else {
                        items(filtered, key = { it.id }) { pr ->
                            val fb = resolveFallbackImagePath(uiState.fallbackImages, "PROGRAMS")
                            val (showDl, isPaidDl) = canShowViewerDownloadButton(
                                uiState.downloadsGlobalEnabled, uiState.downloadsDefaultMode,
                                pr.downloadEnabled, pr.downloadAccessType, pr.videoPath.isNotBlank()
                            )
                            MediaSummaryRowCard(
                                title = pr.title,
                                subtitle = "${pr.hostOrParticipants} • ${pr.qualityLabel}",
                                badge = "تشغيل",
                                imageUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, pr.posterPath.ifBlank { fb }, token),
                                showDownload = showDl,
                                isPaidDownload = isPaidDl,
                                onDownload = { onDownloadProgram(pr) },
                                onClick = { onPlayProgram(pr) }
                            )
                        }
                    }
                }
            }
            "LIVE_TV" -> {
                val filtered = remember(uiState.liveChannels, category.id) {
                    uiState.liveChannels.filter { it.isStreamingEnabled && (it.categoryId == category.id || category.id == 0L) }
                }
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (filtered.isEmpty()) {
                        item { ViewerEmptyCard(Icons.Default.Podcasts, "لا توجد قنوات بث مباشر", "القنوات قيد التجهيز من الإدارة") }
                    } else {
                        items(filtered, key = { it.id }) { ch ->
                            val fb = resolveFallbackImagePath(uiState.fallbackImages, "LIVE")
                            MediaSummaryRowCard(
                                title = ch.name,
                                subtitle = "${ch.categoryGroup} • ${ch.qualityLabel}",
                                badge = "مباشر LIVE",
                                imageUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, ch.logoPath.ifBlank { fb }, token),
                                onClick = { onPlayChannel(ch) }
                            )
                        }
                    }
                }
            }
            "QURAN", "AUDIO" -> {
                val filtered = remember(uiState.audioFiles, category.id) { uiState.audioFiles.filter { it.categoryId == category.id } }
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (filtered.isEmpty()) {
                        item { ViewerEmptyCard(Icons.Default.Headphones, "لا توجد صوتيات", "المكتبة الصوتية فارغة حالياً") }
                    } else {
                        items(filtered, key = { it.id }) { au ->
                            val fb = resolveFallbackImagePath(uiState.fallbackImages, "AUDIO")
                            val (showDl, isPaidDl) = canShowViewerDownloadButton(
                                uiState.downloadsGlobalEnabled, uiState.downloadsDefaultMode,
                                au.downloadEnabled, au.downloadAccessType, au.audioPath.isNotBlank()
                            )
                            MediaSummaryRowCard(
                                title = au.title,
                                subtitle = "${au.artistOrReciter} • ${au.albumOrSurah}",
                                badge = "استماع",
                                imageUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, au.coverPath.ifBlank { fb }, token),
                                showDownload = showDl,
                                isPaidDownload = isPaidDl,
                                onDownload = { onDownloadAudio(au) },
                                onClick = { onPlayAudio(au) }
                            )
                        }
                    }
                }
            }
            "BOOKS", "CULTURAL_LIBRARY" -> {
                val filtered = remember(uiState.books, category.id) { uiState.books.filter { it.categoryId == category.id } }
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (filtered.isEmpty()) {
                        item { ViewerEmptyCard(Icons.AutoMirrored.Filled.LibraryBooks, "لا توجد كتب", "لم تتم إضافة كتب لهذا القسم") }
                    } else {
                        items(filtered, key = { it.id }) { book ->
                            val prog = uiState.downloadProgressMap["BOOK_${book.id}"]
                            ViewerGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    val fb = resolveFallbackImagePath(uiState.fallbackImages, "BOOKS")
                                    val coverUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, book.coverPath.ifBlank { fb }, token)
                                    val (showDl, isPaidDl) = canShowViewerDownloadButton(
                                        uiState.downloadsGlobalEnabled, uiState.downloadsDefaultMode,
                                        book.downloadEnabled, book.downloadAccessType, book.filePath.isNotBlank()
                                    )
                                    Box(modifier = Modifier.size(64.dp, 86.dp).clip(RoundedCornerShape(10.dp)).background(DeepNavyElevated)) {
                                        if (coverUrl.isNotBlank()) {
                                            AsyncImage(model = ImageRequest.Builder(ctx).data(coverUrl).crossfade(true).build(), contentDescription = book.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(book.title, style = MaterialTheme.typography.titleMedium, color = CrispWhite, fontWeight = FontWeight.Black)
                                        Text("${book.author} • ${book.fileFormat} • ${formatBytesSize(book.fileSizeBytes)}", style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                                        Text("التحميلات: ${book.downloadCount}", style = MaterialTheme.typography.labelSmall, color = RoyalGoldBright)
                                    }
                                    if (showDl) {
                                        Button(
                                            onClick = { onDownloadBook(book) },
                                            colors = ButtonDefaults.buttonColors(containerColor = if (isPaidDl) CinemaRed else RoyalBlueBright),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = "تحميل", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                if (prog != null && prog < 1f) {
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(progress = { prog }, modifier = Modifier.fillMaxWidth(), color = EmeraldSuccess)
                                }
                            }
                        }
                    }
                }
            }
            "APPS" -> {
                val filtered = remember(uiState.androidApps, selectedSub) {
                    uiState.androidApps.filter { selectedSub == "الكل" || it.subCategory == selectedSub }
                }
                LazyRow(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(APP_SUBCATEGORIES) { sc ->
                        FilterChip(selected = selectedSub == sc, onClick = { selectedSub = sc }, label = { Text(sc) })
                    }
                }
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (filtered.isEmpty()) {
                        item { ViewerEmptyCard(Icons.Default.Android, "لا توجد تطبيقات", "متجر تطبيقات الاستراحة فارغ في هذا التصنيف") }
                    } else {
                        items(filtered, key = { it.id }) { appItem ->
                            val (showDl, _) = canShowViewerDownloadButton(
                                uiState.downloadsGlobalEnabled, uiState.downloadsDefaultMode,
                                appItem.downloadEnabled, appItem.downloadAccessType, appItem.filePath.isNotBlank()
                            )
                            PlayStoreAppCard(
                                appItem = appItem,
                                baseUrl = uiState.baseUrl,
                                token = token,
                                fallbackIconPath = resolveFallbackImagePath(uiState.fallbackImages, "APPS"),
                                showDownload = showDl,
                                progress = uiState.downloadProgressMap["APP_${appItem.id}"],
                                onDownload = { onDownloadApp(appItem) }
                            )
                        }
                    }
                }
            }
            else -> {
                Box(modifier = Modifier.padding(16.dp)) {
                    ViewerEmptyCard(Icons.Default.FolderOpen, category.title, "اختر قسماً آخر للاستعراض")
                }
            }
        }
    }
}

@Composable
private fun PlayStoreAppCard(
    appItem: AndroidAppDto,
    baseUrl: String,
    token: String,
    fallbackIconPath: String = "",
    showDownload: Boolean = true,
    progress: Float?,
    onDownload: () -> Unit
) {
    val ctx = LocalContext.current
    val iconUrl = LoungeApiClient.buildAssetUrl(baseUrl, appItem.iconPath.ifBlank { fallbackIconPath }, token)
    val screenshots = remember(appItem.screenshotsJson) {
        runCatching { Json.decodeFromString<List<String>>(appItem.screenshotsJson) }.getOrDefault(emptyList())
    }
    ViewerGlassCard(borderColor = RoyalBlueBright.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier.size(62.dp).clip(RoundedCornerShape(16.dp)).background(DeepNavyElevated),
                contentAlignment = Alignment.Center
            ) {
                if (iconUrl.isNotBlank()) {
                    AsyncImage(model = ImageRequest.Builder(ctx).data(iconUrl).crossfade(true).build(), contentDescription = appItem.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Default.Android, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(34.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(appItem.name, style = MaterialTheme.typography.titleMedium, color = CrispWhite, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    ViewerPillBadge("v${appItem.versionName}", RoyalBlueDeep, RoyalGoldBright)
                }
                Text("${appItem.subCategory} • ${appItem.developer.ifBlank { "ABOTALAL Store" }}", style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                Text("${formatBytesSize(appItem.fileSizeBytes)} • ${appItem.downloadCount} تحميل", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
            }
            if (showDownload) {
                Button(
                    onClick = onDownload,
                    colors = ButtonDefaults.buttonColors(containerColor = if (progress != null && progress >= 1f) EmeraldSuccess else CinemaRed),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (progress != null && progress >= 1f) "تم التحميل" else "تحميل", fontWeight = FontWeight.Bold)
                }
            }
        }
        if (appItem.description.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(appItem.description, style = MaterialTheme.typography.bodySmall, color = SoftSilver, maxLines = 3)
        }
        if (appItem.changelog.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text("ما الجديد: ${appItem.changelog}", style = MaterialTheme.typography.labelSmall, color = RoyalGoldBright)
        }
        if (screenshots.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(screenshots) { rel ->
                    val sUrl = LoungeApiClient.buildAssetUrl(baseUrl, rel, token)
                    AsyncImage(
                        model = ImageRequest.Builder(ctx).data(sUrl).crossfade(true).build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(110.dp, 180.dp).clip(RoundedCornerShape(12.dp))
                    )
                }
            }
        }
        if (progress != null && progress < 1f) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = RoyalGoldBright)
        }
    }
}

@Composable
private fun MediaSummaryRowCard(
    title: String,
    subtitle: String,
    badge: String,
    imageUrl: String,
    showDownload: Boolean = false,
    isPaidDownload: Boolean = false,
    onDownload: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val ctx = LocalContext.current
    ViewerGlassCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.size(68.dp, 92.dp).clip(RoundedCornerShape(12.dp)).background(DeepNavyElevated), contentAlignment = Alignment.Center) {
                if (imageUrl.isNotBlank()) {
                    AsyncImage(model = ImageRequest.Builder(ctx).data(imageUrl).crossfade(true).build(), contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = RoyalGoldBright)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = CrispWhite, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SoftSilver, maxLines = 2, overflow = TextOverflow.Ellipsis)
                ViewerPillBadge(badge, RoyalBlue, CrispWhite)
            }
            if (showDownload && onDownload != null) {
                IconButton(
                    onClick = onDownload,
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(if (isPaidDownload) CinemaRed else RoyalGold)
                ) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = "تحميل سريع",
                        tint = if (isPaidDownload) CrispWhite else DeepNavyVoid,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Icon(Icons.Default.PlayCircleFilled, contentDescription = "فتح", tint = CinemaRed, modifier = Modifier.size(34.dp))
        }
    }
}

@Composable
fun SeriesDetailScreen(
    details: SeriesDetailsResponse,
    uiState: ViewerUiState,
    onBack: () -> Unit,
    onToggleFavorite: (Long, String) -> Unit,
    onPlayEpisode: (EpisodeDto, EpisodeDto?) -> Unit,
    onDownloadEpisode: (EpisodeDto) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val token = uiState.viewer?.sessionToken.orEmpty()
    val series = details.series
    val isFav = uiState.favorites.any { it.contentType == "SERIES" && it.contentId == series.id }
    var selectedSeasonId by remember(series.id, details.seasons) {
        mutableLongStateOf(details.seasons.firstOrNull()?.id ?: 0L)
    }
    val episodesInSeason = remember(details.episodes, selectedSeasonId) {
        val list = if (selectedSeasonId == 0L) details.episodes else details.episodes.filter { it.seasonId == selectedSeasonId }
        list.sortedBy { it.episodeNumber }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Box(modifier = Modifier.fillMaxWidth().height(290.dp).background(DeepNavyCard)) {
                val fb = resolveFallbackImagePath(uiState.fallbackImages, "SERIES")
                val coverUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, series.coverPath.ifBlank { series.posterPath }.ifBlank { fb }, token)
                if (coverUrl.isNotBlank()) {
                    AsyncImage(model = ImageRequest.Builder(ctx).data(coverUrl).crossfade(true).build(), contentDescription = series.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(DeepNavyVoid.copy(alpha = 0.55f), Color.Transparent, DeepNavyVoid))))
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.statusBarsPadding().padding(12.dp).clip(CircleShape).background(RoyalBlue.copy(alpha = 0.78f))
                ) {
                    Icon(Icons.Default.ArrowForward, contentDescription = "رجوع", tint = CrispWhite)
                }
                Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                    Text(series.title, style = MaterialTheme.typography.headlineLarge, color = CrispWhite, fontWeight = FontWeight.Black)
                    Text("${series.genre} • ${series.country} • ${series.releaseYear} • ★ ${series.rating}", style = MaterialTheme.typography.bodySmall, color = RoyalGoldBright)
                }
            }
        }

        item {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val first = episodesInSeason.firstOrNull()
                            if (first != null) onPlayEpisode(first, episodesInSeason.getOrNull(1))
                        },
                        enabled = episodesInSeason.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("مشاهدة الآن", fontWeight = FontWeight.Black)
                    }
                    OutlinedButton(
                        onClick = { onToggleFavorite(series.id, series.title) },
                        border = BorderStroke(1.dp, RoyalGoldBright),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(if (isFav) Icons.Default.BookmarkAdded else Icons.Default.BookmarkBorder, contentDescription = null, tint = RoyalGoldBright)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isFav) "بالمفضلة" else "مفضلة", color = CrispWhite)
                    }
                }
                if (series.description.isNotBlank()) {
                    ViewerGlassCard {
                        Text(series.description, style = MaterialTheme.typography.bodyMedium, color = SoftSilver)
                        if (series.authors.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text("التأليف والإخراج: ${series.authors}", style = MaterialTheme.typography.labelSmall, color = RoyalGoldBright)
                        }
                    }
                }
                if (details.seasons.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(details.seasons, key = { it.id }) { s ->
                            FilterChip(
                                selected = s.id == selectedSeasonId,
                                onClick = { selectedSeasonId = s.id },
                                label = { Text(s.title.ifBlank { "الموسم ${s.seasonNumber}" }) }
                            )
                        }
                    }
                }
            }
        }

        items(episodesInSeason.indices.toList(), key = { idx -> episodesInSeason[idx].id }) { idx ->
            val ep = episodesInSeason[idx]
            val next = episodesInSeason.getOrNull(idx + 1)
            val (showDl, isPaidDl) = canShowViewerDownloadButton(
                uiState.downloadsGlobalEnabled, uiState.downloadsDefaultMode,
                ep.downloadEnabled, ep.downloadAccessType, ep.videoPath.isNotBlank() && !ep.sourceType.equals("YOUTUBE", true)
            )
            ViewerGlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp).clickable { onPlayEpisode(ep, next) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(color = CinemaRed, shape = CircleShape, modifier = Modifier.size(40.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = CrispWhite)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("الحلقة ${ep.episodeNumber}: ${ep.title}", style = MaterialTheme.typography.titleSmall, color = CrispWhite, fontWeight = FontWeight.Black)
                        Text("${ep.qualityLabel} • ${formatSecondsLabel(ep.durationSec)} • ${ep.viewCount} مشاهدة", style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                    }
                    if (showDl) {
                        IconButton(
                            onClick = { onDownloadEpisode(ep) },
                            modifier = Modifier.size(48.dp).clip(CircleShape).background(if (isPaidDl) CinemaRed else RoyalGold)
                        ) {
                            Icon(
                                Icons.Default.Download,
                                contentDescription = "تحميل الحلقة",
                                tint = if (isPaidDl) CrispWhite else DeepNavyVoid,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchScreen(
    uiState: ViewerUiState,
    onSearch: (query: String, section: String, translation: String, onlyNew: Boolean) -> Unit,
    onOpenSeries: (SeriesDto) -> Unit,
    onPlayMovie: (MovieDto) -> Unit,
    onPlayProgram: (ProgramDto) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var section by remember { mutableStateOf("") }
    var onlyNew by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        ViewerTopWaveHeader(title = "البحث في الاستراحة", subtitle = "ابحث عن المسلسلات والأفلام والبرامج والتطبيقات")
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    onSearch(it, section, "", onlyNew)
                },
                label = { Text("اكتب اسم المسلسل، الفيلم، الكتاب أو التطبيق...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = RoyalGoldBright) },
                singleLine = true,
                colors = viewerDarkFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("viewer_search_input")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val filters = listOf("" to "الكل", "SERIES" to "مسلسلات", "MOVIES" to "أفلام", "PROGRAMS" to "برامج", "APPS" to "تطبيقات", "BOOKS" to "كتب")
                items(filters) { (key, label) ->
                    FilterChip(
                        selected = section == key,
                        onClick = {
                            section = key
                            onSearch(query, section, "", onlyNew)
                        },
                        label = { Text(label) }
                    )
                }
            }
        }

        val res = uiState.searchResults
        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (res == null) {
                item { ViewerEmptyCard(Icons.Default.Search, "ابدأ البحث الآن", "اكتب أي كلمة للبحث في كافة أقسام الاستراحة") }
            } else if (res.total == 0) {
                item { ViewerEmptyCard(Icons.Default.SearchOff, "لا توجد نتائج", "جرب كلمة بحث مختلفة") }
            } else {
                items(res.series, key = { "s_${it.id}" }) { ser ->
                    MediaSummaryRowCard(ser.title, "مسلسل • ${ser.genre}", "عرض", LoungeApiClient.buildAssetUrl(uiState.baseUrl, ser.posterPath, uiState.viewer?.sessionToken.orEmpty())) {
                        onOpenSeries(ser)
                    }
                }
                items(res.movies, key = { "m_${it.id}" }) { mov ->
                    MediaSummaryRowCard(mov.title, "فيلم • ${mov.qualityLabel}", "مشاهدة", LoungeApiClient.buildAssetUrl(uiState.baseUrl, mov.posterPath, uiState.viewer?.sessionToken.orEmpty())) {
                        onPlayMovie(mov)
                    }
                }
                items(res.programs, key = { "p_${it.id}" }) { pr ->
                    MediaSummaryRowCard(pr.title, "برنامج • ${pr.hostOrParticipants}", "تشغيل", LoungeApiClient.buildAssetUrl(uiState.baseUrl, pr.posterPath, uiState.viewer?.sessionToken.orEmpty())) {
                        onPlayProgram(pr)
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsAndFavoritesScreen(
    uiState: ViewerUiState,
    onTapNotification: (NotificationDto) -> Unit,
    onOpenSeries: (SeriesDto) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        ViewerTopWaveHeader(title = "الإشعارات والمفضلة", subtitle = "تنبيهات الإدارة وقائمة المفضلة")
        TabRow(selectedTabIndex = tab, containerColor = DeepNavySurface, contentColor = RoyalGoldBright) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("الإشعارات (${uiState.notifications.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("المفضلة (${uiState.favorites.size})") })
        }
        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (tab == 0) {
                if (uiState.notifications.isEmpty()) {
                    item { ViewerEmptyCard(Icons.Default.NotificationsNone, "لا توجد إشعارات", "ستصلك تنبيهات الحلقات الجديدة والإدارة هنا") }
                } else {
                    items(uiState.notifications, key = { it.id }) { n ->
                        ViewerGlassCard(borderColor = RoyalGold.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth().clickable { onTapNotification(n) }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = RoyalGoldBright)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(n.title, style = MaterialTheme.typography.titleSmall, color = CrispWhite, fontWeight = FontWeight.Black)
                                    Text(n.body, style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                                }
                            }
                        }
                    }
                }
            } else {
                val favSeries = uiState.favorites.mapNotNull { fav -> uiState.series.firstOrNull { it.id == fav.contentId && fav.contentType == "SERIES" } }
                if (favSeries.isEmpty()) {
                    item { ViewerEmptyCard(Icons.Default.BookmarkBorder, "المفضلة فارغة", "أضف مسلسلاتك المفضلة لسهولة الوصول إليها") }
                } else {
                    items(favSeries, key = { it.id }) { ser ->
                        MediaSummaryRowCard(ser.title, ser.genre, "فتح", LoungeApiClient.buildAssetUrl(uiState.baseUrl, ser.posterPath, uiState.viewer?.sessionToken.orEmpty())) {
                            onOpenSeries(ser)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AccountAndChatScreen(
    uiState: ViewerUiState,
    onRedeemCode: (String) -> Unit,
    onSendChat: (String) -> Unit,
    onOpenLogin: () -> Unit,
    onOpenSubscribe: () -> Unit,
    onSwitchServer: () -> Unit
) {
    var codeInput by remember { mutableStateOf("") }
    var chatInput by remember { mutableStateOf("") }
    val viewer = uiState.viewer

    Column(modifier = Modifier.fillMaxSize()) {
        ViewerTopWaveHeader(title = "الحساب والمحادثة", subtitle = viewer?.displayName ?: "مشاهد")
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ViewerGlassCard(borderColor = RoyalGold.copy(alpha = 0.7f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(color = RoyalBlue, shape = CircleShape, modifier = Modifier.size(48.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = RoyalGoldBright)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(viewer?.displayName ?: "زائر", style = MaterialTheme.typography.titleMedium, color = CrispWhite, fontWeight = FontWeight.Black)
                            Text(
                                if (viewer?.hasActivePaidSubscription == true) "مشترك مفعل (VIP)" else "حساب ضيف / مجاني",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (viewer?.hasActivePaidSubscription == true) EmeraldSuccess else RoyalGoldBright
                            )
                            if (!viewer?.phoneNumber.isNullOrBlank()) {
                                Text("الهاتف: ${viewer?.phoneNumber}", style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                            }
                        }
                        OutlinedButton(onClick = onSwitchServer, border = BorderStroke(1.dp, SubtleBorder)) {
                            Text("تغيير الخادم", color = CrispWhite)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onOpenLogin, modifier = Modifier.weight(1f)) {
                            Text("دخول المشتركين", color = RoyalGoldBright)
                        }
                        OutlinedButton(onClick = onOpenSubscribe, modifier = Modifier.weight(1f)) {
                            Text("طلب اشتراك", color = CrispWhite)
                        }
                    }
                }
            }

            item {
                ViewerGlassCard {
                    Text("تفعيل كود اشتراك", style = MaterialTheme.typography.titleSmall, color = RoyalGoldBright, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it },
                            label = { Text("كود الاشتراك") },
                            singleLine = true,
                            colors = viewerDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onRedeemCode(codeInput)
                                codeInput = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                            modifier = Modifier.height(52.dp)
                        ) { Text("تفعيل") }
                    }
                }
            }

            item {
                Text("المحادثة المباشرة مع إدارة الاستراحة", style = MaterialTheme.typography.titleMedium, color = RoyalGoldBright, fontWeight = FontWeight.Black)
            }

            if (uiState.chatMessages.isEmpty()) {
                item { ViewerEmptyCard(Icons.Default.Forum, "لا توجد رسائل", "أرسل رسالتك أو طلبك لإدارة الاستراحة") }
            } else {
                items(uiState.chatMessages, key = { it.id }) { m ->
                    val isAdmin = m.senderType == "ADMIN"
                    ViewerGlassCard(
                        borderColor = if (isAdmin) RoyalGoldBright else RoyalBlueBright.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(m.senderName.ifBlank { if (isAdmin) "الإدارة" else "مشاهد" }, style = MaterialTheme.typography.labelSmall, color = if (isAdmin) RoyalGoldBright else RoyalBlueGlow, fontWeight = FontWeight.Black)
                        Spacer(Modifier.height(3.dp))
                        Text(m.body, style = MaterialTheme.typography.bodyMedium, color = CrispWhite)
                    }
                }
            }
        }

        if (uiState.chatEnabled) {
            Row(
                modifier = Modifier.fillMaxWidth().background(DeepNavySurface).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = chatInput,
                    onValueChange = { chatInput = it },
                    placeholder = { Text("اكتب رسالتك للإدارة...", color = MutedSlate) },
                    singleLine = true,
                    colors = viewerDarkFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        onSendChat(chatInput)
                        chatInput = ""
                    },
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(CinemaRed)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال", tint = CrispWhite)
                }
            }
        }
    }
}
