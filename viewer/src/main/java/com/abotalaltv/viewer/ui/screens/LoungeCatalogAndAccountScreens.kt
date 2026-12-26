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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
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
    onDownloadAudio: (AudioFileDto) -> Unit = {},
    onPlayRecentEpisode: (RecentEpisodeDto) -> Unit = {},
    onOpenBook: (BookDto) -> Unit = {},
    onOpenApp: (AndroidAppDto) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val token = uiState.viewer?.sessionToken.orEmpty()
    var selectedSub by remember(category.id) { mutableStateOf("الكل") }
    var selectedTranslation by remember(category.id) { mutableStateOf("الكل") }

    Column(modifier = Modifier.fillMaxSize()) {
        ViewerTopWaveHeader(title = category.title, subtitle = category.description, onBack = onBack)

        when (category.sectionType.uppercase()) {
            "EPISODES" -> {
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (uiState.recentEpisodes.isEmpty()) {
                        item { ViewerEmptyCard(Icons.Default.FiberNew, "لا توجد حلقات جديدة", "لم تتم إضافة حلقات جديدة بعد") }
                    } else {
                        items(uiState.recentEpisodes, key = { it.episode.id }) { rec ->
                            val ep = rec.episode
                            val fb = resolveFallbackImagePath(uiState.fallbackImages, "EPISODES")
                            MediaSummaryRowCard(
                                title = "الحلقة ${ep.episodeNumber}: ${ep.title}",
                                subtitle = "${rec.seriesTitle} • ${ep.qualityLabel} • ${formatSecondsLabel(ep.durationSec)}",
                                badge = "جديد",
                                imageUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, ep.thumbnailPath.ifBlank { rec.seriesPosterPath }.ifBlank { fb }, token),
                                onClick = { onPlayRecentEpisode(rec) }
                            )
                        }
                    }
                }
            }
            "SERIES", "ANIME" -> {
                val filtered = remember(uiState.series, category.id, category.slug, selectedTranslation) {
                    val base = uiState.series.filter { it.categoryId == category.id }
                        .ifEmpty {
                            if (category.slug == "series" || category.slug == "all_series") uiState.series
                            else uiState.series.filter { it.categoryId == 0L }
                        }
                    base.filter { selectedTranslation == "الكل" || it.translationType == selectedTranslation }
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
                val filtered = remember(uiState.movies, category.id, category.slug, selectedTranslation) {
                    val base = uiState.movies.filter { it.categoryId == category.id }
                        .ifEmpty { if (category.slug == "movies") uiState.movies else emptyList() }
                    base.filter { selectedTranslation == "الكل" || it.translationType == selectedTranslation }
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
                                showDownload = showDl && uiState.viewerControl.showDownloadButtons,
                                isPaidDownload = isPaidDl,
                                onDownload = { onDownloadMovie(mov) },
                                onClick = { onPlayMovie(mov) }
                            )
                        }
                    }
                }
            }
            "PROGRAMS", "WRESTLING", "VARIETY_COMEDY" -> {
                val filtered = remember(uiState.programs, category.id, category.slug) {
                    uiState.programs.filter { it.categoryId == category.id }
                        .ifEmpty { if (category.slug == "tv_programs") uiState.programs else emptyList() }
                }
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
                                badge = "تفاصيل",
                                imageUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, pr.posterPath.ifBlank { fb }, token),
                                showDownload = showDl && uiState.viewerControl.showDownloadButtons,
                                isPaidDownload = isPaidDl,
                                onDownload = { onDownloadProgram(pr) },
                                onClick = { onPlayProgram(pr) }
                            )
                        }
                    }
                }
            }
            "LIVE", "LIVE_TV" -> {
                val filtered = remember(uiState.liveChannels, category.id, category.slug) {
                    uiState.liveChannels.filter { it.categoryId == category.id }
                        .ifEmpty { uiState.liveChannels }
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
                                badge = if (ch.isStreamingEnabled) "مباشر LIVE" else "جاهز",
                                imageUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, ch.logoPath.ifBlank { fb }, token),
                                onClick = { onPlayChannel(ch) }
                            )
                        }
                    }
                }
            }
            "QURAN", "AUDIO" -> {
                val filtered = remember(uiState.audioFiles, category.id, category.slug) {
                    uiState.audioFiles.filter { it.categoryId == category.id }
                        .ifEmpty { if (category.slug == "audio") uiState.audioFiles else emptyList() }
                }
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
                                showDownload = showDl && uiState.viewerControl.showDownloadButtons,
                                isPaidDownload = isPaidDl,
                                onDownload = { onDownloadAudio(au) },
                                onClick = { onPlayAudio(au) }
                            )
                        }
                    }
                }
            }
            "BOOKS", "CULTURAL_LIBRARY" -> {
                val filtered = remember(uiState.books, category.id, category.slug) {
                    uiState.books.filter { it.categoryId == category.id }
                        .ifEmpty { if (category.slug == "books") uiState.books else emptyList() }
                }
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (filtered.isEmpty()) {
                        item { ViewerEmptyCard(Icons.AutoMirrored.Filled.LibraryBooks, "لا توجد كتب", "لم تتم إضافة كتب لهذا القسم") }
                    } else {
                        items(filtered, key = { it.id }) { book ->
                            val prog = uiState.downloadProgressMap["BOOK_${book.id}"]
                            ViewerGlassCard(modifier = Modifier.fillMaxWidth().clickable { onOpenBook(book) }) {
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
                                    if (showDl && uiState.viewerControl.showDownloadButtons) {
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
                            Box(modifier = Modifier.clickable { onOpenApp(appItem) }) {
                                PlayStoreAppCard(
                                    appItem = appItem,
                                    baseUrl = uiState.baseUrl,
                                    token = token,
                                    fallbackIconPath = resolveFallbackImagePath(uiState.fallbackImages, "APPS"),
                                    showDownload = showDl && uiState.viewerControl.showDownloadButtons,
                                    progress = uiState.downloadProgressMap["APP_${appItem.id}"],
                                    onDownload = { onDownloadApp(appItem) }
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                // Smart fallback: show any items matching this categoryId across all collections
                val fbSeries = uiState.series.filter { it.categoryId == category.id }
                val fbMovies = uiState.movies.filter { it.categoryId == category.id }
                val fbPrograms = uiState.programs.filter { it.categoryId == category.id }
                val fbChannels = uiState.liveChannels.filter { it.categoryId == category.id }
                val fbAudio = uiState.audioFiles.filter { it.categoryId == category.id }
                val fbBooks = uiState.books.filter { it.categoryId == category.id }
                val fbApps = uiState.androidApps.filter { it.categoryId == category.id }
                val isEmptyAll = fbSeries.isEmpty() && fbMovies.isEmpty() && fbPrograms.isEmpty() &&
                    fbChannels.isEmpty() && fbAudio.isEmpty() && fbBooks.isEmpty() && fbApps.isEmpty()
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isEmptyAll) {
                        item { ViewerEmptyCard(Icons.Default.FolderOpen, category.title, "لا يوجد محتوى مضاف داخل هذا القسم حالياً") }
                    } else {
                        items(fbSeries, key = { "fbs_${it.id}" }) { ser ->
                            MediaSummaryRowCard(ser.title, ser.genre, "مسلسل", LoungeApiClient.buildAssetUrl(uiState.baseUrl, ser.posterPath, token)) { onOpenSeries(ser) }
                        }
                        items(fbMovies, key = { "fbm_${it.id}" }) { mov ->
                            MediaSummaryRowCard(mov.title, mov.genre, "فيلم", LoungeApiClient.buildAssetUrl(uiState.baseUrl, mov.posterPath, token)) { onPlayMovie(mov) }
                        }
                        items(fbPrograms, key = { "fbp_${it.id}" }) { pr ->
                            MediaSummaryRowCard(pr.title, pr.genre, "برنامج", LoungeApiClient.buildAssetUrl(uiState.baseUrl, pr.posterPath, token)) { onPlayProgram(pr) }
                        }
                        items(fbChannels, key = { "fbc_${it.id}" }) { ch ->
                            MediaSummaryRowCard(ch.name, ch.categoryGroup, if (ch.isStreamingEnabled) "LIVE" else "قناة", LoungeApiClient.buildAssetUrl(uiState.baseUrl, ch.logoPath, token)) { onPlayChannel(ch) }
                        }
                        items(fbAudio, key = { "fba_${it.id}" }) { au ->
                            MediaSummaryRowCard(au.title, au.artistOrReciter, "صوتيات", LoungeApiClient.buildAssetUrl(uiState.baseUrl, au.coverPath, token)) { onPlayAudio(au) }
                        }
                        items(fbBooks, key = { "fbb_${it.id}" }) { bk ->
                            MediaSummaryRowCard(bk.title, bk.author, bk.fileFormat, LoungeApiClient.buildAssetUrl(uiState.baseUrl, bk.coverPath, token)) { onOpenBook(bk) }
                        }
                        items(fbApps, key = { "fbap_${it.id}" }) { ap ->
                            MediaSummaryRowCard(ap.name, ap.subCategory, "APK", LoungeApiClient.buildAssetUrl(uiState.baseUrl, ap.iconPath, token)) { onOpenApp(ap) }
                        }
                    }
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
    onDownloadEpisode: (EpisodeDto) -> Unit = {},
    onShareSeries: (String, String) -> Unit = { _, _ -> },
    onOpenSeries: (SeriesDto) -> Unit = {},
    onGoHome: () -> Unit = onBack,
    onOpenSearch: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val token = uiState.viewer?.sessionToken.orEmpty()
    val vc = uiState.viewerControl
    val series = details.series
    val isFav = uiState.favorites.any { it.contentType == "SERIES" && it.contentId == series.id }
    var selectedSeasonId by remember(series.id, details.seasons) {
        mutableLongStateOf(details.seasons.firstOrNull()?.id ?: 0L)
    }
    var selectedTab by remember(series.id) { mutableIntStateOf(0) } // 0=الحلقات, 1=تفاصيل المسلسل, 2=معلومات إضافية
    val episodesInSeason = remember(details.episodes, selectedSeasonId) {
        val list = if (selectedSeasonId == 0L) details.episodes else details.episodes.filter { it.seasonId == selectedSeasonId }
        list.sortedBy { it.episodeNumber }
    }
    val similarSeries = remember(uiState.series, series.id, series.categoryId, series.genre) {
        uiState.series.filter { it.id != series.id }
            .sortedByDescending {
                (if (it.categoryId == series.categoryId) 2 else 0) +
                    (if (it.genre.isNotBlank() && it.genre == series.genre) 1 else 0)
            }
            .take(10)
    }
    val fb = resolveFallbackImagePath(uiState.fallbackImages, "SERIES")
    val coverUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, series.coverPath.ifBlank { series.posterPath }.ifBlank { fb }, token)
    val posterUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, series.posterPath.ifBlank { series.coverPath }.ifBlank { fb }, token)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RoyalBlueDeep, DeepNavyVoid, DeepNavySurface))),
        contentPadding = PaddingValues(bottom = 30.dp)
    ) {
        // Luxury Broadcast Top Wave Bar matching screenshot
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(RoyalBlueDeep, RoyalBlueBright, RoyalBlueDeep)))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(DeepNavyVoid.copy(alpha = 0.45f))
                        .border(1.dp, CrispWhite.copy(alpha = 0.35f), CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "رجوع", tint = CrispWhite)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("ABOTALAL", color = CrispWhite, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge)
                    Text("TV", color = CinemaRed, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (vc.showSearchButton) {
                        IconButton(
                            onClick = onOpenSearch,
                            modifier = Modifier.size(48.dp).clip(CircleShape).background(DeepNavyVoid.copy(alpha = 0.45f))
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "بحث", tint = CrispWhite)
                        }
                    }
                    IconButton(
                        onClick = onGoHome,
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(DeepNavyVoid.copy(alpha = 0.45f))
                    ) {
                        Icon(Icons.Default.Home, contentDescription = "الرئيسية", tint = RoyalGoldBright)
                    }
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(Brush.horizontalGradient(listOf(CinemaRed, RoyalGoldBright, CinemaRed))))
        }

        // Hero Backdrop + Red "مشاهدة الآن" CTA
        item {
            Box(modifier = Modifier.fillMaxWidth().height(248.dp).background(DeepNavyCard)) {
                if (coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(ctx).data(coverUrl).crossfade(true).build(),
                        contentDescription = series.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(DeepNavyVoid.copy(alpha = 0.2f), Color.Transparent, RoyalBlueDeep.copy(alpha = 0.96f)))
                    )
                )
                if (series.isNew) {
                    Surface(
                        color = CinemaRed,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, RoyalGoldBright),
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                    ) {
                        Text("مضاف حديثاً", color = CrispWhite, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                    }
                }
                Button(
                    onClick = {
                        val first = episodesInSeason.firstOrNull()
                        if (first != null) onPlayEpisode(first, episodesInSeason.getOrNull(1))
                    },
                    enabled = episodesInSeason.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, CrispWhite.copy(alpha = 0.65f)),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp).height(48.dp).testTag("series_hero_watch_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = CrispWhite)
                    Spacer(Modifier.width(4.dp))
                    Text("مشاهدة الآن", fontWeight = FontWeight.Black, color = CrispWhite)
                }
            }
        }

        // Main Luxury Navy Info Panel (Floating Poster + Gold Rating + Metadata Strip + Action Pills)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF0A2463),
                border = BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(RoyalBlueBright, RoyalGoldBright, RoyalBlueBright))),
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(width = 102.dp, height = 148.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(2.dp, CrispWhite.copy(alpha = 0.9f), RoundedCornerShape(14.dp))
                                .background(DeepNavyElevated)
                        ) {
                            if (posterUrl.isNotBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(ctx).data(posterUrl).crossfade(true).build(),
                                    contentDescription = series.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.LiveTv, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.align(Alignment.Center).size(36.dp))
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(modifier = Modifier.width(3.dp).height(26.dp).background(CinemaRed, RoundedCornerShape(999.dp)))
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        series.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = CrispWhite,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Icon(Icons.Default.Star, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(18.dp))
                                        Text(
                                            if (series.rating > 0f) "${String.format("%.1f", series.rating)} / 10" else "9.0 / 10",
                                            color = CrispWhite,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Text("(${details.episodes.size} حلقة)", color = SoftSilver, fontSize = 10.sp)
                                }
                            }

                            Text(
                                text = series.description.ifBlank { "مسلسل مميز متاح للمشاهدة والتحميل بجودة عالية عبر استراحة ABOTALAL TV." },
                                style = MaterialTheme.typography.bodySmall,
                                color = CrispWhite.copy(alpha = 0.88f),
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )

                            HorizontalDivider(color = CrispWhite.copy(alpha = 0.16f))

                            // Metadata strip with vertical dividers (matching screenshot)
                            val metaCols = listOf(
                                Triple(Icons.Default.Layers, "المواسم", "${details.seasons.size.coerceAtLeast(series.seasonsCount)}"),
                                Triple(Icons.Default.TheaterComedy, "النوع", series.genre.ifBlank { "دراما" }),
                                Triple(Icons.Default.Public, "الدولة", series.country.ifBlank { "عربي" }),
                                Triple(Icons.Default.Translate, "اللغة", series.language.ifBlank { series.translationType }),
                                Triple(Icons.Default.CalendarMonth, "العام", "${series.releaseYear}")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                metaCols.forEachIndexed { idx, (ic, lbl, valTxt) ->
                                    if (idx > 0) {
                                        Box(modifier = Modifier.width(1.dp).height(34.dp).background(CrispWhite.copy(alpha = 0.2f)))
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                        Icon(ic, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(15.dp))
                                        Text(lbl, color = SoftSilver, fontSize = 9.sp, maxLines = 1)
                                        Text(valTxt, color = CrispWhite, fontWeight = FontWeight.Black, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }

                    if (series.authors.isNotBlank()) {
                        Text(
                            "المؤلفون: ${series.authors}   |   الأجزاء: ${details.seasons.size.coerceAtLeast(series.seasonsCount)} أجزاء",
                            color = RoyalGoldBright,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // 3 Pill Buttons: مشاهدة الآن | مشاركة | إضافة إلى المفضلة
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val first = episodesInSeason.firstOrNull()
                                if (first != null) onPlayEpisode(first, episodesInSeason.getOrNull(1))
                            },
                            enabled = episodesInSeason.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, CrispWhite.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1.2f).height(48.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("مشاهدة الآن", fontWeight = FontWeight.Black, maxLines = 1)
                        }
                        if (vc.showShareButtons) {
                            Button(
                                onClick = { onShareSeries(series.title, "${series.title}\n${series.description}\nعبر استراحة ABOTALAL TV") },
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, CrispWhite.copy(alpha = 0.45f)),
                                modifier = Modifier.weight(0.9f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "مشاركة", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("مشاركة", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                        if (vc.showFavoritesButton) {
                            Button(
                                onClick = { onToggleFavorite(series.id, series.title) },
                                colors = ButtonDefaults.buttonColors(containerColor = if (isFav) RoyalGold else RoyalBlueDeep),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, RoyalGoldBright),
                                modifier = Modifier.weight(1.05f).height(48.dp)
                            ) {
                                Icon(
                                    if (isFav) Icons.Default.BookmarkAdded else Icons.Default.BookmarkBorder,
                                    contentDescription = "المفضلة",
                                    tint = if (isFav) DeepNavyVoid else RoyalGoldBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    if (isFav) "بالمفضلة" else "المفضلة",
                                    color = if (isFav) DeepNavyVoid else CrispWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Luxury White/Red Segmented Tab Bar matching screenshot
        item {
            val tabs = listOf(
                Triple("الحلقات", Icons.Default.PlayArrow, 0),
                Triple("تفاصيل المسلسل", Icons.Default.Info, 1),
                Triple("معلومات إضافية", Icons.Default.FormatListBulleted, 2)
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = CrispWhite,
                shadowElevation = 5.dp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(3.dp)) {
                    tabs.forEach { (label, icon, idx) ->
                        val active = selectedTab == idx
                        Surface(
                            onClick = { selectedTab = idx },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) CinemaRed else Color.Transparent,
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(icon, contentDescription = null, tint = if (active) CrispWhite else RoyalBlueDeep, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(label, color = if (active) CrispWhite else RoyalBlueDeep, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                if (details.seasons.size > 1) {
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(details.seasons, key = { it.id }) { s ->
                                val active = s.id == selectedSeasonId
                                Surface(
                                    onClick = { selectedSeasonId = s.id },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) CinemaRed else Color(0xFF071B4C),
                                    border = BorderStroke(1.dp, if (active) RoyalGoldBright else RoyalBlueBright)
                                ) {
                                    Text(
                                        s.title.ifBlank { "الموسم ${s.seasonNumber}" },
                                        color = CrispWhite,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF071B4C),
                        border = BorderStroke(1.dp, RoyalBlueBright.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(19.dp))
                                Text("الحلقات المتاحة (${episodesInSeason.size})", color = CrispWhite, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                            }

                            if (episodesInSeason.isEmpty()) {
                                ViewerEmptyCard(Icons.Default.VideoLibrary, "لا توجد حلقات في هذا الموسم", "ستظهر الحلقات فور إضافتها من الإدارة")
                            } else {
                                episodesInSeason.forEachIndexed { idx, ep ->
                                    val next = episodesInSeason.getOrNull(idx + 1)
                                    val (showDl, isPaidDl) = canShowViewerDownloadButton(
                                        uiState.downloadsGlobalEnabled, uiState.downloadsDefaultMode,
                                        ep.downloadEnabled, ep.downloadAccessType,
                                        ep.videoPath.isNotBlank() && !ep.sourceType.equals("YOUTUBE", true)
                                    )
                                    val epThumb = LoungeApiClient.buildAssetUrl(
                                        uiState.baseUrl,
                                        ep.thumbnailPath.ifBlank { series.posterPath }.ifBlank { fb },
                                        token
                                    )
                                    Surface(
                                        onClick = { onPlayEpisode(ep, next) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = DeepNavyCard,
                                        border = BorderStroke(1.dp, RoyalBlueBright.copy(alpha = 0.55f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier.size(104.dp, 64.dp).clip(RoundedCornerShape(10.dp)).background(DeepNavyElevated)
                                            ) {
                                                if (epThumb.isNotBlank()) {
                                                    AsyncImage(
                                                        model = ImageRequest.Builder(ctx).data(epThumb).crossfade(true).build(),
                                                        contentDescription = ep.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                Box(modifier = Modifier.fillMaxSize().background(DeepNavyVoid.copy(alpha = 0.35f)))
                                                Surface(color = CinemaRed, shape = CircleShape, modifier = Modifier.align(Alignment.Center).size(30.dp)) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = CrispWhite, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    "الحلقة ${ep.episodeNumber}: ${ep.title}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = CrispWhite,
                                                    fontWeight = FontWeight.Black,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "${ep.qualityLabel} • ${formatSecondsLabel(ep.durationSec)} • ${ep.viewCount} مشاهدة",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = RoyalGoldBright
                                                )
                                            }
                                            if (vc.showDownloadButtons && showDl) {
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
                    }
                }
            }
            1 -> item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF071B4C),
                    border = BorderStroke(1.dp, RoyalBlueBright.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("قصة المسلسل وتفاصيله", color = RoyalGoldBright, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                        Text(series.description.ifBlank { "لا يوجد وصف تفصيلي بعد." }, color = CrispWhite.copy(alpha = 0.92f), style = MaterialTheme.typography.bodyMedium)
                        if (series.authors.isNotBlank()) {
                            Text("المؤلفون / الإخراج: ${series.authors}", color = RoyalGoldBright, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            else -> item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF071B4C),
                    border = BorderStroke(1.dp, RoyalBlueBright.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("معلومات إضافية", color = RoyalGoldBright, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                        listOf(
                            "التصنيف الفرعي" to series.subCategory.ifBlank { "عام" },
                            "النوع" to series.genre.ifBlank { "دراما" },
                            "الدولة" to series.country.ifBlank { "غير محدد" },
                            "اللغة / الدبلجة" to series.translationType,
                            "عام الإصدار" to series.releaseYear.toString(),
                            "عدد المواسم" to details.seasons.size.coerceAtLeast(series.seasonsCount).toString(),
                            "عدد الحلقات" to details.episodes.size.toString(),
                            "حالة الوصول" to if (series.accessType == "PAID") "مشتركين VIP" else "مجاني للجميع"
                        ).forEach { (k, v) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(k, color = SoftSilver, style = MaterialTheme.typography.bodySmall)
                                Text(v, color = CrispWhite, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            }
                            HorizontalDivider(color = CrispWhite.copy(alpha = 0.1f))
                        }
                    }
                }
            }
        }

        // Similar Series Carousel matching screenshot
        if (similarSeries.isNotEmpty()) {
            item {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF071B4C),
                    border = BorderStroke(1.dp, RoyalBlueBright.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(20.dp))
                            Text("مسلسلات مشابهة", color = CrispWhite, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(similarSeries, key = { it.id }) { sim ->
                                PosterTileCard(
                                    title = sim.title,
                                    badge = if (sim.isNew) "جديد" else "★ ${String.format("%.1f", sim.rating.takeIf { it > 0f } ?: 8.5f)}",
                                    subtitle = sim.genre,
                                    imageUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, sim.posterPath.ifBlank { sim.coverPath }.ifBlank { fb }, token),
                                    cardWidth = 118.dp,
                                    imageHeight = 158.dp,
                                    onClick = { onOpenSeries(sim) }
                                )
                            }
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
