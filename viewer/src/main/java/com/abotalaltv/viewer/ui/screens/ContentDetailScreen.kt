package com.abotalaltv.viewer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import coil.request.ImageRequest
import com.abotalaltv.viewer.R
import com.abotalaltv.viewer.model.*
import com.abotalaltv.viewer.network.LoungeApiClient
import com.abotalaltv.viewer.theme.*
import com.abotalaltv.viewer.ui.components.*
import com.abotalaltv.viewer.viewmodel.ViewerUiState
import kotlinx.serialization.json.Json

sealed class ViewerContentDetailTarget {
    data class MovieDetail(val movie: MovieDto) : ViewerContentDetailTarget()
    data class ProgramDetail(val program: ProgramDto) : ViewerContentDetailTarget()
    data class ChannelDetail(val channel: LiveChannelDto) : ViewerContentDetailTarget()
    data class AudioDetail(val audio: AudioFileDto) : ViewerContentDetailTarget()
    data class BookDetail(val book: BookDto) : ViewerContentDetailTarget()
    data class AppDetail(val app: AndroidAppDto) : ViewerContentDetailTarget()
}

private data class DetailMetaItem(
    val icon: ImageVector,
    val label: String,
    val value: String
)

@Composable
fun ContentDetailScreen(
    target: ViewerContentDetailTarget,
    uiState: ViewerUiState,
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onOpenSearch: () -> Unit,
    onToggleFavorite: (contentType: String, contentId: Long, title: String) -> Unit,
    onShare: (title: String, body: String) -> Unit,
    onPlayMovie: (MovieDto) -> Unit,
    onDownloadMovie: (MovieDto) -> Unit,
    onPlayProgram: (ProgramDto) -> Unit,
    onDownloadProgram: (ProgramDto) -> Unit,
    onPlayChannel: (LiveChannelDto) -> Unit,
    onPlayAudio: (AudioFileDto) -> Unit,
    onDownloadAudio: (AudioFileDto) -> Unit,
    onDownloadBook: (BookDto) -> Unit,
    onDownloadApp: (AndroidAppDto) -> Unit,
    onOpenRelated: (ViewerContentDetailTarget) -> Unit
) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val token = uiState.viewer?.sessionToken.orEmpty()
    val vc = uiState.viewerControl

    val title: String
    val subtitleBadge: String
    val description: String
    val creditsLine: String
    val ratingText: String
    val ratingSub: String
    val posterRel: String
    val coverRel: String
    val fallbackSection: String
    val contentType: String
    val contentId: Long
    val primaryActionLabel: String
    val primaryActionIcon: ImageVector
    val isLiveTarget: Boolean
    val showDownloadBtn: Boolean
    val isPaidDownload: Boolean
    val metaItems: List<DetailMetaItem>
    val extraRows: List<Pair<String, String>>
    val screenshots: List<String>

    when (target) {
        is ViewerContentDetailTarget.MovieDetail -> {
            val m = target.movie
            val (canDl, paidDl) = canShowViewerDownloadButton(
                uiState.downloadsGlobalEnabled, uiState.downloadsDefaultMode,
                m.downloadEnabled, m.downloadAccessType, m.videoPath.isNotBlank() && !m.sourceType.equals("YOUTUBE", true)
            )
            title = m.title
            subtitleBadge = if (m.accessType == "PAID") "فيلم VIP" else if (m.isNew) "فيلم جديد" else "فيلم"
            description = m.description.ifBlank { "استمتع بمشاهدة فيلم ${m.title} بجودة عالية عبر شبكة الاستراحة المحلية." }
            creditsLine = listOfNotNull(
                m.director.takeIf { it.isNotBlank() }?.let { "إخراج: $it" },
                m.cast.takeIf { it.isNotBlank() }?.let { "بطولة: $it" }
            ).joinToString("  |  ")
            ratingText = if (m.rating > 0f) String.format("%.1f / 10", m.rating) else "HD"
            ratingSub = m.qualityLabel.ifBlank { "1080p" }
            posterRel = m.posterPath.ifBlank { m.coverPath }
            coverRel = m.coverPath.ifBlank { m.posterPath }
            fallbackSection = "MOVIES"
            contentType = "MOVIE"
            contentId = m.id
            primaryActionLabel = "مشاهدة الآن"
            primaryActionIcon = Icons.Default.PlayArrow
            isLiveTarget = false
            showDownloadBtn = vc.showDownloadButtons && canDl
            isPaidDownload = paidDl
            metaItems = listOf(
                DetailMetaItem(Icons.Default.HighQuality, "الجودة", m.qualityLabel.ifBlank { "HD" }),
                DetailMetaItem(Icons.Default.TheaterComedy, "النوع", m.genre.ifBlank { "عام" }),
                DetailMetaItem(Icons.Default.Translate, "النسخة", m.translationType.ifBlank { "أصلي" }),
                DetailMetaItem(Icons.Default.Schedule, "المدة", if (m.durationMin > 0) "${m.durationMin} د" else "كامل"),
                DetailMetaItem(Icons.Default.CalendarMonth, "العام", m.releaseYear.toString())
            )
            extraRows = listOfNotNull(
                m.subCategory.takeIf { it.isNotBlank() }?.let { "التصنيف الفرعي" to it },
                m.director.takeIf { it.isNotBlank() }?.let { "المخرج" to it },
                m.cast.takeIf { it.isNotBlank() }?.let { "طاقم التمثيل" to it },
                "نوع الوصول" to if (m.accessType == "PAID") "مشتركين VIP" else "مجاني للجميع"
            )
            screenshots = emptyList()
        }

        is ViewerContentDetailTarget.ProgramDetail -> {
            val p = target.program
            val (canDl, paidDl) = canShowViewerDownloadButton(
                uiState.downloadsGlobalEnabled, uiState.downloadsDefaultMode,
                p.downloadEnabled, p.downloadAccessType, p.videoPath.isNotBlank() && !p.sourceType.equals("YOUTUBE", true)
            )
            title = p.title
            subtitleBadge = if (p.isNew) "عرض جديد" else "برنامج"
            description = p.description.ifBlank { "شاهد ${p.title} بجودة عالية عبر استراحة ABOTALAL TV." }
            creditsLine = p.hostOrParticipants.takeIf { it.isNotBlank() }?.let { "تقديم / مشاركة: $it" }.orEmpty()
            ratingText = p.qualityLabel.ifBlank { "HD" }
            ratingSub = if (p.durationMin > 0) "${p.durationMin} دقيقة" else "بث محلي"
            posterRel = p.posterPath
            coverRel = p.posterPath
            fallbackSection = "PROGRAMS"
            contentType = "PROGRAM"
            contentId = p.id
            primaryActionLabel = "مشاهدة الآن"
            primaryActionIcon = Icons.Default.PlayArrow
            isLiveTarget = false
            showDownloadBtn = vc.showDownloadButtons && canDl
            isPaidDownload = paidDl
            metaItems = listOf(
                DetailMetaItem(Icons.Default.HighQuality, "الجودة", p.qualityLabel.ifBlank { "HD" }),
                DetailMetaItem(Icons.Default.Tv, "النوع", p.genre.ifBlank { "برنامج" }),
                DetailMetaItem(Icons.Default.Schedule, "المدة", if (p.durationMin > 0) "${p.durationMin} د" else "—"),
                DetailMetaItem(Icons.Default.CalendarMonth, "العام", p.releaseYear.toString())
            )
            extraRows = listOfNotNull(
                p.hostOrParticipants.takeIf { it.isNotBlank() }?.let { "تقديم ومشاركة" to it },
                "نوع المصدر" to p.sourceType
            )
            screenshots = emptyList()
        }

        is ViewerContentDetailTarget.ChannelDetail -> {
            val ch = target.channel
            title = ch.name
            subtitleBadge = if (ch.isStreamingEnabled) "مباشر LIVE" else "قناة جاهزة"
            description = ch.description.ifBlank { "بث تلفزيوني مباشر لقناة ${ch.name} ضمن باقة ABOTALAL TV." }
            creditsLine = "مجموعة القناة: ${ch.categoryGroup.ifBlank { "عامة" }}  |  المصدر: ${ch.sourceType}"
            ratingText = if (ch.isStreamingEnabled) "LIVE" else "ON"
            ratingSub = ch.qualityLabel.ifBlank { "HD" }
            posterRel = ch.logoPath
            coverRel = ch.logoPath
            fallbackSection = "LIVE"
            contentType = "CHANNEL"
            contentId = ch.id
            primaryActionLabel = "تشغيل البث المباشر"
            primaryActionIcon = Icons.Default.LiveTv
            isLiveTarget = true
            showDownloadBtn = false
            isPaidDownload = false
            metaItems = listOf(
                DetailMetaItem(Icons.Default.Podcasts, "الحالة", if (ch.isStreamingEnabled) "مباشر" else "جاهز"),
                DetailMetaItem(Icons.Default.HighQuality, "الجودة", ch.qualityLabel.ifBlank { "HD" }),
                DetailMetaItem(Icons.Default.Category, "الباقة", ch.categoryGroup.ifBlank { "عامة" }),
                DetailMetaItem(Icons.Default.Router, "البروتوكول", ch.sourceType.ifBlank { "HLS" })
            )
            extraRows = listOf(
                "نوع البث" to ch.sourceType,
                "الوصول" to if (ch.accessType == "PAID") "مشتركين VIP" else "مجاني للجميع"
            )
            screenshots = emptyList()
        }

        is ViewerContentDetailTarget.AudioDetail -> {
            val au = target.audio
            val (canDl, paidDl) = canShowViewerDownloadButton(
                uiState.downloadsGlobalEnabled, uiState.downloadsDefaultMode,
                au.downloadEnabled, au.downloadAccessType, au.audioPath.isNotBlank() && !au.sourceType.equals("YOUTUBE", true)
            )
            title = au.title
            subtitleBadge = "صوتيات"
            description = au.description.ifBlank { "${au.artistOrReciter} • ${au.albumOrSurah}".trim(' ', '•').ifBlank { "استماع مباشر بجودة عالية عبر الاستراحة." } }
            creditsLine = listOfNotNull(
                au.artistOrReciter.takeIf { it.isNotBlank() }?.let { "القارئ / الفنان: $it" },
                au.albumOrSurah.takeIf { it.isNotBlank() }?.let { "الألبوم / السورة: $it" }
            ).joinToString("  |  ")
            ratingText = "HQ"
            ratingSub = if (au.durationSec > 0) formatSecondsLabel(au.durationSec) else "MP3"
            posterRel = au.coverPath
            coverRel = au.coverPath
            fallbackSection = "AUDIO"
            contentType = "AUDIO"
            contentId = au.id
            primaryActionLabel = "استماع الآن"
            primaryActionIcon = Icons.Default.Headphones
            isLiveTarget = false
            showDownloadBtn = vc.showDownloadButtons && canDl
            isPaidDownload = paidDl
            metaItems = listOf(
                DetailMetaItem(Icons.Default.GraphicEq, "النوع", "صوتي"),
                DetailMetaItem(Icons.Default.Schedule, "المدة", if (au.durationSec > 0) formatSecondsLabel(au.durationSec) else "—"),
                DetailMetaItem(Icons.Default.Album, "الألبوم", au.albumOrSurah.ifBlank { "مفرد" })
            )
            extraRows = listOfNotNull(
                au.artistOrReciter.takeIf { it.isNotBlank() }?.let { "القارئ / المنشد" to it },
                au.albumOrSurah.takeIf { it.isNotBlank() }?.let { "الألبوم / السورة" to it }
            )
            screenshots = emptyList()
        }

        is ViewerContentDetailTarget.BookDetail -> {
            val b = target.book
            val (canDl, paidDl) = canShowViewerDownloadButton(
                uiState.downloadsGlobalEnabled, uiState.downloadsDefaultMode,
                b.downloadEnabled, b.downloadAccessType, b.filePath.isNotBlank()
            )
            title = b.title
            subtitleBadge = b.fileFormat.ifBlank { "PDF" }
            description = b.description.ifBlank { "كتاب إلكتروني متاح للتحميل السريع من مكتبة ABOTALAL TV." }
            creditsLine = listOfNotNull(
                b.author.takeIf { it.isNotBlank() }?.let { "المؤلف: $it" },
                b.publisher.takeIf { it.isNotBlank() }?.let { "الناشر: $it" }
            ).joinToString("  |  ")
            ratingText = b.fileFormat.ifBlank { "PDF" }
            ratingSub = "${b.downloadCount} تحميل"
            posterRel = b.coverPath
            coverRel = b.coverPath
            fallbackSection = "BOOKS"
            contentType = "BOOK"
            contentId = b.id
            primaryActionLabel = "تحميل الكتاب"
            primaryActionIcon = Icons.Default.Download
            isLiveTarget = false
            showDownloadBtn = vc.showDownloadButtons && canDl
            isPaidDownload = paidDl
            metaItems = listOf(
                DetailMetaItem(Icons.AutoMirrored.Filled.LibraryBooks, "الصيغة", b.fileFormat.ifBlank { "PDF" }),
                DetailMetaItem(Icons.Default.MenuBook, "الصفحات", if (b.pagesCount > 0) "${b.pagesCount}" else "—"),
                DetailMetaItem(Icons.Default.DataUsage, "الحجم", formatBytesSize(b.fileSizeBytes)),
                DetailMetaItem(Icons.Default.CalendarMonth, "العام", b.releaseYear.toString())
            )
            extraRows = listOfNotNull(
                b.author.takeIf { it.isNotBlank() }?.let { "المؤلف" to it },
                b.publisher.takeIf { it.isNotBlank() }?.let { "دار النشر" to it },
                "عدد التحميلات" to "${b.downloadCount}"
            )
            screenshots = emptyList()
        }

        is ViewerContentDetailTarget.AppDetail -> {
            val a = target.app
            val (canDl, paidDl) = canShowViewerDownloadButton(
                uiState.downloadsGlobalEnabled, uiState.downloadsDefaultMode,
                a.downloadEnabled, a.downloadAccessType, a.filePath.isNotBlank()
            )
            title = a.name
            subtitleBadge = "v${a.versionName}"
            description = a.description.ifBlank { "تطبيق Android جاهز للتحميل المحلي السريع من متجر ABOTALAL TV." }
            creditsLine = listOfNotNull(
                a.developer.takeIf { it.isNotBlank() }?.let { "المطور: $it" },
                a.subCategory.takeIf { it.isNotBlank() }?.let { "التصنيف: $it" }
            ).joinToString("  |  ")
            ratingText = "APK"
            ratingSub = "${a.downloadCount} تحميل"
            posterRel = a.iconPath
            coverRel = a.iconPath
            fallbackSection = "APPS"
            contentType = "APP"
            contentId = a.id
            primaryActionLabel = "تحميل التطبيق (${formatBytesSize(a.fileSizeBytes)})"
            primaryActionIcon = Icons.Default.Android
            isLiveTarget = false
            showDownloadBtn = vc.showDownloadButtons && canDl
            isPaidDownload = paidDl
            metaItems = listOf(
                DetailMetaItem(Icons.Default.Verified, "الإصدار", "v${a.versionName}"),
                DetailMetaItem(Icons.Default.Category, "القسم", a.subCategory.ifBlank { "عام" }),
                DetailMetaItem(Icons.Default.DataUsage, "الحجم", formatBytesSize(a.fileSizeBytes)),
                DetailMetaItem(Icons.Default.Download, "التحميلات", "${a.downloadCount}")
            )
            extraRows = listOfNotNull(
                a.packageName.takeIf { it.isNotBlank() }?.let { "اسم الحزمة" to it },
                a.changelog.takeIf { it.isNotBlank() }?.let { "ما الجديد" to it },
                a.developer.takeIf { it.isNotBlank() }?.let { "المطور" to it }
            )
            screenshots = runCatching { Json.decodeFromString<List<String>>(a.screenshotsJson) }.getOrDefault(emptyList())
        }
    }

    val isFav = uiState.favorites.any { it.contentType == contentType && it.contentId == contentId }
    val fb = resolveFallbackImagePath(uiState.fallbackImages, fallbackSection)
    val posterUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, posterRel.ifBlank { fb }, token)
    val coverUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, coverRel.ifBlank { posterRel }.ifBlank { fb }, token)

    val triggerPrimary: () -> Unit = {
        when (target) {
            is ViewerContentDetailTarget.MovieDetail -> onPlayMovie(target.movie)
            is ViewerContentDetailTarget.ProgramDetail -> onPlayProgram(target.program)
            is ViewerContentDetailTarget.ChannelDetail -> onPlayChannel(target.channel)
            is ViewerContentDetailTarget.AudioDetail -> onPlayAudio(target.audio)
            is ViewerContentDetailTarget.BookDetail -> onDownloadBook(target.book)
            is ViewerContentDetailTarget.AppDetail -> onDownloadApp(target.app)
        }
    }
    val triggerDownload: () -> Unit = {
        when (target) {
            is ViewerContentDetailTarget.MovieDetail -> onDownloadMovie(target.movie)
            is ViewerContentDetailTarget.ProgramDetail -> onDownloadProgram(target.program)
            is ViewerContentDetailTarget.AudioDetail -> onDownloadAudio(target.audio)
            is ViewerContentDetailTarget.BookDetail -> onDownloadBook(target.book)
            is ViewerContentDetailTarget.AppDetail -> onDownloadApp(target.app)
            is ViewerContentDetailTarget.ChannelDetail -> Unit
        }
    }

    val relatedTargets = remember(target, uiState.movies, uiState.programs, uiState.liveChannels, uiState.audioFiles, uiState.books, uiState.androidApps) {
        when (target) {
            is ViewerContentDetailTarget.MovieDetail ->
                uiState.movies.filter { it.id != target.movie.id }.take(10).map { ViewerContentDetailTarget.MovieDetail(it) }
            is ViewerContentDetailTarget.ProgramDetail ->
                uiState.programs.filter { it.id != target.program.id && it.categoryId == target.program.categoryId }
                    .ifEmpty { uiState.programs.filter { it.id != target.program.id } }
                    .take(10).map { ViewerContentDetailTarget.ProgramDetail(it) }
            is ViewerContentDetailTarget.ChannelDetail ->
                uiState.liveChannels.filter { it.id != target.channel.id }.take(10).map { ViewerContentDetailTarget.ChannelDetail(it) }
            is ViewerContentDetailTarget.AudioDetail ->
                uiState.audioFiles.filter { it.id != target.audio.id }.take(10).map { ViewerContentDetailTarget.AudioDetail(it) }
            is ViewerContentDetailTarget.BookDetail ->
                uiState.books.filter { it.id != target.book.id }.take(10).map { ViewerContentDetailTarget.BookDetail(it) }
            is ViewerContentDetailTarget.AppDetail ->
                uiState.androidApps.filter { it.id != target.app.id }.take(10).map { ViewerContentDetailTarget.AppDetail(it) }
        }
    }

    var selectedTab by remember(contentType, contentId) { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RoyalBlueDeep, DeepNavyVoid, DeepNavySurface))),
        contentPadding = PaddingValues(bottom = 30.dp)
    ) {
        // Luxury Broadcast Top Wave Bar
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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

        // Hero Banner Artwork with Watch CTA
        item {
            Box(modifier = Modifier.fillMaxWidth().height(235.dp).background(DeepNavyCard)) {
                if (coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(ctx).data(coverUrl).crossfade(true).build(),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_viewer_portal_bg),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(DeepNavyVoid.copy(alpha = 0.25f), Color.Transparent, RoyalBlueDeep.copy(alpha = 0.96f))
                        )
                    )
                )
                Surface(
                    color = if (isLiveTarget) CinemaRed else RoyalBlueBright.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, RoyalGoldBright),
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                ) {
                    Text(
                        text = subtitleBadge,
                        color = CrispWhite,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                Button(
                    onClick = triggerPrimary,
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, CrispWhite.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(14.dp)
                        .height(48.dp)
                        .testTag("detail_hero_primary_btn")
                ) {
                    Icon(primaryActionIcon, contentDescription = null, tint = CrispWhite)
                    Spacer(Modifier.width(6.dp))
                    Text(primaryActionLabel, fontWeight = FontWeight.Black, color = CrispWhite)
                }
            }
        }

        // Main Luxury Info Panel (Blue/Navy/Gold card matching screenshot)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF0A2463),
                border = BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(RoyalBlueBright, RoyalGoldBright, RoyalBlueBright))),
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(width = 104.dp, height = 148.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(2.dp, CrispWhite.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                                .background(DeepNavyElevated)
                        ) {
                            if (posterUrl.isNotBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(ctx).data(posterUrl).crossfade(true).build(),
                                    contentDescription = title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(primaryActionIcon, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.align(Alignment.Center).size(38.dp))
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
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = CrispWhite,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Icon(Icons.Default.Star, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(18.dp))
                                        Text(ratingText, color = CrispWhite, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleSmall)
                                    }
                                    Text(ratingSub, color = SoftSilver, fontSize = 10.sp)
                                }
                            }

                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodySmall,
                                color = CrispWhite.copy(alpha = 0.88f),
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )

                            HorizontalDivider(color = CrispWhite.copy(alpha = 0.16f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                metaItems.forEachIndexed { i, meta ->
                                    if (i > 0) {
                                        Box(modifier = Modifier.width(1.dp).height(34.dp).background(CrispWhite.copy(alpha = 0.22f)))
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                        Icon(meta.icon, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(16.dp))
                                        Text(meta.label, color = SoftSilver, fontSize = 10.sp, maxLines = 1)
                                        Text(meta.value, color = CrispWhite, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }

                    if (creditsLine.isNotBlank()) {
                        Text(creditsLine, color = RoyalGoldBright, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }

                    // Action Pills Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = triggerPrimary,
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, CrispWhite.copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1.25f).height(48.dp)
                        ) {
                            Icon(primaryActionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (primaryActionLabel.length > 14) "تشغيل / تحميل" else primaryActionLabel, fontWeight = FontWeight.Black, maxLines = 1)
                        }
                        if (vc.showShareButtons) {
                            Button(
                                onClick = { onShare(title, "$title\n$description\nعبر استراحة ABOTALAL TV") },
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, CrispWhite.copy(alpha = 0.4f)),
                                modifier = Modifier.weight(0.9f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "مشاركة", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("مشاركة", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                        if (vc.showFavoritesButton) {
                            Button(
                                onClick = { onToggleFavorite(contentType, contentId, title) },
                                colors = ButtonDefaults.buttonColors(containerColor = if (isFav) RoyalGold else RoyalBlueDeep),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, RoyalGoldBright),
                                modifier = Modifier.weight(0.95f).height(48.dp)
                            ) {
                                Icon(
                                    if (isFav) Icons.Default.BookmarkAdded else Icons.Default.BookmarkBorder,
                                    contentDescription = "المفضلة",
                                    tint = if (isFav) DeepNavyVoid else RoyalGoldBright,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    if (isFav) "مضاف" else "المفضلة",
                                    color = if (isFav) DeepNavyVoid else CrispWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (showDownloadBtn) {
                        Button(
                            onClick = triggerDownload,
                            colors = ButtonDefaults.buttonColors(containerColor = if (isPaidDownload) CinemaRedDeep else RoyalGold),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (isPaidDownload) RoyalGoldBright else DeepNavyVoid.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("detail_luxury_download_btn")
                        ) {
                            Icon(
                                Icons.Default.Download,
                                contentDescription = "تحميل",
                                tint = if (isPaidDownload) CrispWhite else DeepNavyVoid
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isPaidDownload) "تحميل سريع (خاص بالمشتركين VIP)" else "تحميل مباشر سريع بأقصى سرعة للشبكة",
                                color = if (isPaidDownload) CrispWhite else DeepNavyVoid,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }

        // Luxury Segmented Tabs (تفاصيل / معلومات إضافية / لقطات)
        item {
            val tabLabels = buildList {
                add("نظرة عامة")
                add("معلومات إضافية")
                if (screenshots.isNotEmpty()) add("لقطات الشاشة")
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = CrispWhite,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(3.dp)) {
                    tabLabels.forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Surface(
                            onClick = { selectedTab = idx },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) CinemaRed else Color.Transparent,
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    label,
                                    color = if (active) CrispWhite else RoyalBlueDeep,
                                    fontWeight = FontWeight.Black,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }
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
                when (selectedTab) {
                    0 -> Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("الوصف الكامل", color = RoyalGoldBright, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                        Text(description, color = CrispWhite.copy(alpha = 0.92f), style = MaterialTheme.typography.bodyMedium)
                    }
                    1 -> Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("تفاصيل ومعلومات فنية", color = RoyalGoldBright, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                        extraRows.forEach { (k, v) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(k, color = SoftSilver, style = MaterialTheme.typography.bodySmall)
                                Text(v, color = CrispWhite, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End)
                            }
                            HorizontalDivider(color = CrispWhite.copy(alpha = 0.1f))
                        }
                    }
                    else -> LazyRow(
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(screenshots) { rel ->
                            val sUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, rel, token)
                            AsyncImage(
                                model = ImageRequest.Builder(ctx).data(sUrl).crossfade(true).build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(130.dp, 220.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, RoyalGoldBright, RoundedCornerShape(14.dp))
                            )
                        }
                    }
                }
            }
        }

        // Related Items Carousel
        if (relatedTargets.isNotEmpty()) {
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
                            Text("محتوى مشابه", color = CrispWhite, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(relatedTargets) { relTarget ->
                                val (rTitle, rBadge, rImg) = when (relTarget) {
                                    is ViewerContentDetailTarget.MovieDetail -> Triple(relTarget.movie.title, relTarget.movie.qualityLabel, relTarget.movie.posterPath)
                                    is ViewerContentDetailTarget.ProgramDetail -> Triple(relTarget.program.title, relTarget.program.qualityLabel, relTarget.program.posterPath)
                                    is ViewerContentDetailTarget.ChannelDetail -> Triple(relTarget.channel.name, if (relTarget.channel.isStreamingEnabled) "LIVE" else "قناة", relTarget.channel.logoPath)
                                    is ViewerContentDetailTarget.AudioDetail -> Triple(relTarget.audio.title, "صوتي", relTarget.audio.coverPath)
                                    is ViewerContentDetailTarget.BookDetail -> Triple(relTarget.book.title, relTarget.book.fileFormat, relTarget.book.coverPath)
                                    is ViewerContentDetailTarget.AppDetail -> Triple(relTarget.app.name, "v${relTarget.app.versionName}", relTarget.app.iconPath)
                                }
                                PosterTileCard(
                                    title = rTitle,
                                    badge = rBadge,
                                    subtitle = "",
                                    imageUrl = LoungeApiClient.buildAssetUrl(uiState.baseUrl, rImg.ifBlank { fb }, token),
                                    onClick = { onOpenRelated(relTarget) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
