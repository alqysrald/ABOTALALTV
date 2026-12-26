package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.*
import com.example.data.repository.AbotalalRepository
import com.example.media.ApkExtractedMetadata
import com.example.media.StreamCheckResult
import com.example.media.StreamValidator
import com.example.media.UploadProgressState
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.util.formatBytes
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Composable
fun MovieEditorScreen(
    categoryId: Long,
    existing: MovieEntity?,
    activeUpload: UploadProgressState?,
    streamCheckResult: StreamCheckResult?,
    resolveLocalFile: (String) -> File?,
    onImportMedia: (Uri, String, (MediaFileEntity) -> Unit) -> Unit,
    onTestStreamUrl: (String, String) -> Unit,
    onClearStreamCheck: () -> Unit,
    onCancelUpload: () -> Unit,
    onSave: (MovieEntity) -> Unit,
    onBack: () -> Unit
) {
    DisposableEffect(Unit) { onDispose { onClearStreamCheck() } }

    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var year by remember(existing) { mutableStateOf((existing?.releaseYear ?: 2026).toString()) }
    var language by remember(existing) { mutableStateOf(existing?.language ?: "العربية") }
    var country by remember(existing) { mutableStateOf(existing?.country ?: "") }
    var genre by remember(existing) { mutableStateOf(existing?.genre ?: "أكشن ودراما") }
    var subCategory by remember(existing) {
        mutableStateOf(
            existing?.subCategory?.let { raw ->
                AbotalalRepository.MOVIE_SUBCATEGORIES.firstOrNull { it == raw || it.endsWith(raw) } ?: AbotalalRepository.MOVIE_SUBCATEGORIES[0]
            } ?: AbotalalRepository.MOVIE_SUBCATEGORIES[0]
        )
    }
    var translationType by remember(existing) { mutableStateOf(existing?.translationType ?: "مترجم") }
    var isNew by remember(existing) { mutableStateOf(existing?.isNew ?: true) }
    var duration by remember(existing) { mutableStateOf((existing?.durationMin ?: 110).toString()) }
    var rating by remember(existing) { mutableStateOf((existing?.rating ?: 8.5f).toString()) }
    var director by remember(existing) { mutableStateOf(existing?.director ?: "") }
    var cast by remember(existing) { mutableStateOf(existing?.castMembers ?: "") }
    var quality by remember(existing) { mutableStateOf(existing?.qualityLabel ?: "1080p") }
    var posterPath by remember(existing) { mutableStateOf(existing?.posterPath ?: "") }
    var inputMode by remember(existing) {
        mutableStateOf(
            when {
                existing?.sourceType == "YOUTUBE" -> "YOUTUBE"
                !existing?.videoUrl.isNullOrBlank() -> "URL"
                else -> "LOCAL"
            }
        )
    }
    var videoPath by remember(existing) { mutableStateOf(existing?.videoPath ?: "") }
    var videoUrl by remember(existing) { mutableStateOf(existing?.videoUrl ?: "") }
    var subPath by remember(existing) { mutableStateOf(existing?.subtitlePath ?: "") }
    var fileSize by remember(existing) { mutableStateOf(existing?.fileSizeBytes ?: 0L) }
    var accessType by remember(existing) { mutableStateOf(existing?.accessType ?: "FREE") }
    var downloadEnabled by remember(existing) { mutableStateOf(existing?.downloadEnabled ?: true) }
    var downloadAccessType by remember(existing) { mutableStateOf(existing?.downloadAccessType ?: "INHERIT") }

    val posterPick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onImportMedia(it, "posters") { m -> posterPath = m.relativePath } }
    }
    val videoPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onImportMedia(it, "videos") { m -> videoPath = m.relativePath; fileSize = m.sizeBytes } }
    }
    val subPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onImportMedia(it, "subtitles") { m -> subPath = m.relativePath } }
    }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(
                title = if (existing == null) "إضافة فيلم جديد" else "تعديل: ${existing.title}",
                subtitle = "دعم الرفع المحلي والروابط المباشرة ويوتيوب",
                onBack = onBack
            )
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                activeUpload?.let { UploadProgressCard(it, onCancelUpload) }

                BlueHeaderFormCard(title = "البيانات الأساسية للفيلم", icon = Icons.Default.Movie, requiredMark = true) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        ContentPosterImage(posterPath, title.ifBlank { "بوستر" }, resolveLocalFile, Modifier.size(72.dp, 100.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("اسم الفيلم *") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                            OutlinedButton(onClick = { posterPick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (posterPath.isBlank()) "اختيار بوستر الفيلم" else "✓ البوستر جاهز")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("القصة والوصف") }, colors = abotalalLightFieldColors(), minLines = 3, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("السنة") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text("المدة (د)") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = rating, onValueChange = { rating = it }, label = { Text("التقييم") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = language, onValueChange = { language = it }, label = { Text("اللغة") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("الدولة") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("التصنيف") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = director, onValueChange = { director = it }, label = { Text("المخرج") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = quality, onValueChange = { quality = it }, label = { Text("الجودة") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = cast, onValueChange = { cast = it }, label = { Text("الممثلون") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                }

                BlueHeaderFormCard(title = "القسم الفرعي والترجمة", icon = Icons.Default.Category) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AbotalalRepository.MOVIE_SUBCATEGORIES) { sc ->
                            FilterChip(selected = subCategory == sc, onClick = { subCategory = sc }, label = { Text(sc) })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("مترجم", "مدبلج", "أصلي").forEach { t ->
                            FilterChip(selected = translationType == t, onClick = { translationType = t }, label = { Text(t) })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = accessType == "FREE", onClick = { accessType = "FREE" }, label = { Text("مجاني") })
                            FilterChip(selected = accessType == "PAID", onClick = { accessType = "PAID" }, label = { Text("مدفوع") })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("جديد", color = InkDark, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(4.dp))
                            Switch(checked = isNew, onCheckedChange = { isNew = it })
                        }
                    }
                }

                BlueHeaderFormCard(title = "مصدر فيديو الفيلم والترجمة", icon = Icons.Default.VideoFile) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = inputMode == "LOCAL", onClick = { inputMode = "LOCAL" }, label = { Text("رفع ملف محلي") })
                        FilterChip(selected = inputMode == "URL", onClick = { inputMode = "URL" }, label = { Text("رابط مباشر") })
                        FilterChip(selected = inputMode == "YOUTUBE", onClick = { inputMode = "YOUTUBE" }, label = { Text("يوتيوب") })
                    }
                    Spacer(Modifier.height(8.dp))
                    if (inputMode == "LOCAL") {
                        OutlinedButton(onClick = { videoPick.launch(arrayOf("video/*", "*/*")) }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (videoPath.isBlank()) "اختيار ملف الفيلم (MP4/MKV/WEBM/AVI...)" else "✓ الفيديو: ${videoPath.substringAfterLast('/')}")
                        }
                    } else {
                        OutlinedTextField(
                            value = videoUrl,
                            onValueChange = { videoUrl = it },
                            label = { Text(if (inputMode == "YOUTUBE") "رابط فيلم يوتيوب *" else "رابط الفيلم (.mp4 / .mkv / .m3u8 / .mpd) *") },
                            colors = abotalalLightFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { onTestStreamUrl(videoUrl, inputMode) }, modifier = Modifier.fillMaxWidth()) {
                            Text("فحص صلاحية الرابط")
                        }
                        streamCheckResult?.let {
                            Text(
                                it.message,
                                color = if (it.isReachable) EmeraldSuccess else if (it.isFormatCompatible) RoyalBlue else CinemaRed,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { subPick.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (subPath.isBlank()) "إضافة ملف ترجمة (.vtt / .srt)" else "✓ الترجمة جاهزة")
                    }
                    Spacer(Modifier.height(10.dp))
                    DownloadControlInlineSection(
                        downloadEnabled = downloadEnabled,
                        downloadAccessType = downloadAccessType,
                        onToggleEnabled = { downloadEnabled = it },
                        onSelectAccessType = { downloadAccessType = it }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onBack,
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) { Text("إلغاء", fontWeight = FontWeight.Black) }

                    Button(
                        onClick = {
                            if (title.isBlank()) return@Button
                            val resolvedUrl = if (inputMode == "LOCAL") "" else videoUrl.trim()
                            val detectedType = if (inputMode == "LOCAL") "LOCAL" else StreamValidator.detectSourceType(resolvedUrl, inputMode)
                            onSave(
                                MovieEntity(
                                    id = existing?.id ?: 0L,
                                    categoryId = existing?.categoryId ?: categoryId,
                                    title = title.trim(),
                                    description = description.trim(),
                                    posterPath = posterPath,
                                    releaseYear = year.toIntOrNull() ?: 2026,
                                    language = language.trim(),
                                    country = country.trim(),
                                    genre = genre.trim(),
                                    durationMin = duration.toIntOrNull() ?: 0,
                                    rating = rating.toFloatOrNull() ?: 0f,
                                    director = director.trim(),
                                    castMembers = cast.trim(),
                                    videoPath = if (inputMode == "LOCAL") videoPath else "",
                                    subtitlePath = subPath,
                                    fileSizeBytes = if (inputMode == "LOCAL") fileSize else 0L,
                                    qualityLabel = quality.trim(),
                                    accessType = accessType,
                                    viewCount = existing?.viewCount ?: 0L,
                                    subCategory = subCategory,
                                    translationType = translationType,
                                    isNew = isNew,
                                    sourceType = detectedType,
                                    videoUrl = resolvedUrl,
                                    downloadEnabled = downloadEnabled,
                                    downloadAccessType = downloadAccessType
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1.4f).height(50.dp)
                    ) { Text("حفظ الفيلم", fontWeight = FontWeight.Black) }
                }
            }
        }
    }
}

@Composable
fun ProgramEditorScreen(
    categoryId: Long,
    categoryTitle: String,
    existing: ProgramEntity?,
    activeUpload: UploadProgressState?,
    streamCheckResult: StreamCheckResult?,
    onImportMedia: (Uri, String, (MediaFileEntity) -> Unit) -> Unit,
    onTestStreamUrl: (String, String) -> Unit,
    onClearStreamCheck: () -> Unit,
    onCancelUpload: () -> Unit,
    onSave: (ProgramEntity) -> Unit,
    onBack: () -> Unit
) {
    DisposableEffect(Unit) { onDispose { onClearStreamCheck() } }

    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var host by remember(existing) { mutableStateOf(existing?.hostOrParticipants ?: "") }
    var genre by remember(existing) { mutableStateOf(existing?.genre ?: categoryTitle) }
    var year by remember(existing) { mutableStateOf((existing?.releaseYear ?: 2026).toString()) }
    var duration by remember(existing) { mutableStateOf((existing?.durationMin ?: 45).toString()) }
    var posterPath by remember(existing) { mutableStateOf(existing?.posterPath ?: "") }
    var inputMode by remember(existing) {
        mutableStateOf(
            when {
                existing?.sourceType == "YOUTUBE" -> "YOUTUBE"
                !existing?.videoUrl.isNullOrBlank() -> "URL"
                else -> "LOCAL"
            }
        )
    }
    var videoPath by remember(existing) { mutableStateOf(existing?.videoPath ?: "") }
    var videoUrl by remember(existing) { mutableStateOf(existing?.videoUrl ?: "") }
    var fileSize by remember(existing) { mutableStateOf(existing?.fileSizeBytes ?: 0L) }
    var isNew by remember(existing) { mutableStateOf(existing?.isNew ?: true) }
    var accessType by remember(existing) { mutableStateOf(existing?.accessType ?: "FREE") }
    var downloadEnabled by remember(existing) { mutableStateOf(existing?.downloadEnabled ?: true) }
    var downloadAccessType by remember(existing) { mutableStateOf(existing?.downloadAccessType ?: "INHERIT") }

    val posterPick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onImportMedia(it, "posters") { m -> posterPath = m.relativePath } }
    }
    val videoPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onImportMedia(it, "videos") { m -> videoPath = m.relativePath; fileSize = m.sizeBytes } }
    }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(title = "إدارة: $categoryTitle", subtitle = "دعم الرفع والروابط ويوتيوب", onBack = onBack)
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                activeUpload?.let { UploadProgressCard(it, onCancelUpload) }

                BlueHeaderFormCard(title = "تفاصيل المحتوى", icon = Icons.Default.LiveTv, requiredMark = true) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("العنوان *") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("الوصف") }, colors = abotalalLightFieldColors(), minLines = 3, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("المشاركون / المقدمون") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("النوع") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("السنة") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text("المدة") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { posterPick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (posterPath.isBlank()) "اختيار صورة البوستر" else "✓ البوستر جاهز")
                    }
                }

                BlueHeaderFormCard(title = "مصدر الفيديو والحالة", icon = Icons.Default.VideoLibrary) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = inputMode == "LOCAL", onClick = { inputMode = "LOCAL" }, label = { Text("رفع ملف") })
                        FilterChip(selected = inputMode == "URL", onClick = { inputMode = "URL" }, label = { Text("رابط مباشر") })
                        FilterChip(selected = inputMode == "YOUTUBE", onClick = { inputMode = "YOUTUBE" }, label = { Text("يوتيوب") })
                    }
                    Spacer(Modifier.height(8.dp))
                    if (inputMode == "LOCAL") {
                        OutlinedButton(onClick = { videoPick.launch(arrayOf("video/*", "*/*")) }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (videoPath.isBlank()) "اختيار ملف الفيديو" else "✓ الفيديو جاهز")
                        }
                    } else {
                        OutlinedTextField(
                            value = videoUrl,
                            onValueChange = { videoUrl = it },
                            label = { Text(if (inputMode == "YOUTUBE") "رابط فيديو يوتيوب *" else "رابط الفيديو المباشر *") },
                            colors = abotalalLightFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { onTestStreamUrl(videoUrl, inputMode) }, modifier = Modifier.fillMaxWidth()) {
                            Text("فحص الرابط")
                        }
                        streamCheckResult?.let {
                            Text(it.message, color = if (it.isReachable) EmeraldSuccess else RoyalBlue, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = accessType == "FREE", onClick = { accessType = "FREE" }, label = { Text("مجاني") })
                            FilterChip(selected = accessType == "PAID", onClick = { accessType = "PAID" }, label = { Text("مدفوع") })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("جديد", color = InkDark)
                            Spacer(Modifier.width(4.dp))
                            Switch(checked = isNew, onCheckedChange = { isNew = it })
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    DownloadControlInlineSection(
                        downloadEnabled = downloadEnabled,
                        downloadAccessType = downloadAccessType,
                        onToggleEnabled = { downloadEnabled = it },
                        onSelectAccessType = { downloadAccessType = it }
                    )
                }

                Button(
                    onClick = {
                        if (title.isBlank()) return@Button
                        val resolvedUrl = if (inputMode == "LOCAL") "" else videoUrl.trim()
                        val detected = if (inputMode == "LOCAL") "LOCAL" else StreamValidator.detectSourceType(resolvedUrl, inputMode)
                        onSave(
                            ProgramEntity(
                                id = existing?.id ?: 0L,
                                categoryId = existing?.categoryId ?: categoryId,
                                title = title.trim(),
                                description = description.trim(),
                                hostOrParticipants = host.trim(),
                                genre = genre.trim(),
                                releaseYear = year.toIntOrNull() ?: 2026,
                                durationMin = duration.toIntOrNull() ?: 0,
                                posterPath = posterPath,
                                videoPath = if (inputMode == "LOCAL") videoPath else "",
                                fileSizeBytes = if (inputMode == "LOCAL") fileSize else 0L,
                                accessType = accessType,
                                viewCount = existing?.viewCount ?: 0L,
                                isNew = isNew,
                                sourceType = detected,
                                videoUrl = resolvedUrl,
                                downloadEnabled = downloadEnabled,
                                downloadAccessType = downloadAccessType
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("حفظ المحتوى", fontWeight = FontWeight.Black) }
            }
        }
    }
}

@Composable
fun LiveChannelEditorScreen(
    categoryId: Long,
    existing: LiveChannelEntity?,
    streamCheckResult: StreamCheckResult?,
    onImportMedia: (Uri, String, (MediaFileEntity) -> Unit) -> Unit,
    onTestStreamUrl: (String, String) -> Unit,
    onClearCheck: () -> Unit,
    onSave: (LiveChannelEntity) -> Unit,
    onBack: () -> Unit
) {
    DisposableEffect(Unit) { onDispose { onClearCheck() } }

    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var streamUrl by remember(existing) { mutableStateOf(existing?.streamUrl ?: "") }
    var sourceType by remember(existing) { mutableStateOf(existing?.sourceType ?: "HLS") }
    var categoryGroup by remember(existing) { mutableStateOf(existing?.categoryGroup ?: "عامة") }
    var qualityLabel by remember(existing) { mutableStateOf(existing?.qualityLabel ?: "FHD") }
    var logoPath by remember(existing) { mutableStateOf(existing?.logoPath ?: "") }
    var isStreaming by remember(existing) { mutableStateOf(existing?.isStreamingEnabled ?: true) }
    var accessType by remember(existing) { mutableStateOf(existing?.accessType ?: "FREE") }

    val logoPick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onImportMedia(it, "posters") { m -> logoPath = m.relativePath } }
    }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(title = if (existing == null) "إضافة قناة بث مباشر" else "تعديل القناة", subtitle = "HLS / DASH / RTSP / MP4 / YouTube Live", onBack = onBack)
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BlueHeaderFormCard(title = "بيانات قناة البث المباشر", icon = Icons.Default.Sensors, requiredMark = true) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم القناة *") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("وصف البث") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = streamUrl,
                        onValueChange = {
                            streamUrl = it
                            if (StreamValidator.isYoutubeUrl(it)) sourceType = "YOUTUBE"
                        },
                        label = { Text("رابط مصدر البث (m3u8 / mpd / mp4 / rtsp / youtube) *") },
                        colors = abotalalLightFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("صيغة البث:", style = MaterialTheme.typography.labelMedium, color = InkDark, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("HLS", "MP4", "DASH", "HTTP_TS", "RTSP", "YOUTUBE")) { t ->
                            FilterChip(selected = sourceType == t, onClick = { sourceType = t }, label = { Text(t) })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("التصنيف والدقة:", style = MaterialTheme.typography.labelMedium, color = InkDark, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("عامة", "رياضية", "أخبار", "وثائقية", "أطفال", "دينية")) { g ->
                            FilterChip(selected = categoryGroup == g, onClick = { categoryGroup = g }, label = { Text(g) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("4K", "FHD", "HD", "SD").forEach { q ->
                            FilterChip(selected = qualityLabel == q, onClick = { qualityLabel = q }, label = { Text(q) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { onTestStreamUrl(streamUrl, sourceType) }, modifier = Modifier.fillMaxWidth()) {
                        Text("فحص صيغة الرابط والاتصال الفعلي")
                    }
                    if (streamCheckResult != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = streamCheckResult.message,
                            color = if (streamCheckResult.isReachable) EmeraldSuccess else if (streamCheckResult.isFormatCompatible) AmberWarning else CinemaRed,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { logoPick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (logoPath.isBlank()) "اختيار شعار القناة" else "✓ الشعار جاهز")
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("تفعيل البث للعملاء", color = InkDark, fontWeight = FontWeight.Bold)
                        Switch(checked = isStreaming, onCheckedChange = { isStreaming = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = accessType == "FREE", onClick = { accessType = "FREE" }, label = { Text("مجاني") })
                        FilterChip(selected = accessType == "PAID", onClick = { accessType = "PAID" }, label = { Text("مدفوع") })
                    }
                }
                Button(
                    onClick = {
                        if (name.isBlank() || streamUrl.isBlank()) return@Button
                        val detected = StreamValidator.detectSourceType(streamUrl.trim(), sourceType)
                        onSave(
                            LiveChannelEntity(
                                id = existing?.id ?: 0L,
                                categoryId = existing?.categoryId ?: categoryId,
                                name = name.trim(),
                                description = description.trim(),
                                streamUrl = streamUrl.trim(),
                                sourceType = detected,
                                logoPath = logoPath,
                                isActive = true,
                                isStreamingEnabled = isStreaming,
                                accessType = accessType,
                                lastCheckStatus = streamCheckResult?.message ?: existing?.lastCheckStatus ?: "تم الحفظ",
                                lastCheckedAt = System.currentTimeMillis(),
                                categoryGroup = categoryGroup,
                                qualityLabel = qualityLabel
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("حفظ القناة", fontWeight = FontWeight.Black) }
            }
        }
    }
}

@Composable
fun AudioEditorScreen(
    categoryId: Long,
    existing: AudioFileEntity?,
    activeUpload: UploadProgressState?,
    onImportMedia: (Uri, String, (MediaFileEntity) -> Unit) -> Unit,
    onCancelUpload: () -> Unit,
    onSave: (AudioFileEntity) -> Unit,
    onBack: () -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var reciter by remember(existing) { mutableStateOf(existing?.artistOrReciter ?: "") }
    var album by remember(existing) { mutableStateOf(existing?.albumOrSurah ?: "") }
    var inputMode by remember(existing) {
        mutableStateOf(
            when {
                existing?.sourceType == "YOUTUBE" -> "YOUTUBE"
                !existing?.audioUrl.isNullOrBlank() -> "URL"
                else -> "LOCAL"
            }
        )
    }
    var audioPath by remember(existing) { mutableStateOf(existing?.audioPath ?: "") }
    var audioUrl by remember(existing) { mutableStateOf(existing?.audioUrl ?: "") }
    var coverPath by remember(existing) { mutableStateOf(existing?.coverPath ?: "") }
    var sizeBytes by remember(existing) { mutableStateOf(existing?.fileSizeBytes ?: 0L) }
    var accessType by remember(existing) { mutableStateOf(existing?.accessType ?: "FREE") }
    var downloadEnabled by remember(existing) { mutableStateOf(existing?.downloadEnabled ?: true) }
    var downloadAccessType by remember(existing) { mutableStateOf(existing?.downloadAccessType ?: "INHERIT") }

    val audioPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onImportMedia(it, "audio") { m -> audioPath = m.relativePath; sizeBytes = m.sizeBytes } }
    }
    val coverPick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onImportMedia(it, "posters") { m -> coverPath = m.relativePath } }
    }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(title = "إضافة ملف صوتي / قرآن كريم", subtitle = "رفع ملف أو رابط صوتي / يوتيوب", onBack = onBack)
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                activeUpload?.let { UploadProgressCard(it, onCancelUpload) }
                BlueHeaderFormCard(title = "بيانات الملف الصوتي", icon = Icons.Default.Headphones, requiredMark = true) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("العنوان *") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = reciter, onValueChange = { reciter = it }, label = { Text("القارئ / المؤدي") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = album, onValueChange = { album = it }, label = { Text("السورة / الألبوم") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = inputMode == "LOCAL", onClick = { inputMode = "LOCAL" }, label = { Text("رفع ملف") })
                        FilterChip(selected = inputMode == "URL", onClick = { inputMode = "URL" }, label = { Text("رابط مباشر") })
                        FilterChip(selected = inputMode == "YOUTUBE", onClick = { inputMode = "YOUTUBE" }, label = { Text("يوتيوب") })
                    }
                    Spacer(Modifier.height(6.dp))
                    if (inputMode == "LOCAL") {
                        OutlinedButton(onClick = { audioPick.launch(arrayOf("audio/*", "*/*")) }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (audioPath.isBlank()) "اختيار الملف الصوتي (MP3 / M4A / AAC / FLAC)" else "✓ الملف الصوتي جاهز")
                        }
                    } else {
                        OutlinedTextField(value = audioUrl, onValueChange = { audioUrl = it }, label = { Text("رابط الصوت / يوتيوب *") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { coverPick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (coverPath.isBlank()) "صورة الغلاف" else "✓ الغلاف جاهز")
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = accessType == "FREE", onClick = { accessType = "FREE" }, label = { Text("مجاني") })
                        FilterChip(selected = accessType == "PAID", onClick = { accessType = "PAID" }, label = { Text("مدفوع") })
                    }
                    Spacer(Modifier.height(10.dp))
                    DownloadControlInlineSection(
                        downloadEnabled = downloadEnabled,
                        downloadAccessType = downloadAccessType,
                        onToggleEnabled = { downloadEnabled = it },
                        onSelectAccessType = { downloadAccessType = it }
                    )
                }
                Button(
                    onClick = {
                        if (title.isBlank()) return@Button
                        val resolvedUrl = if (inputMode == "LOCAL") "" else audioUrl.trim()
                        val detected = if (inputMode == "LOCAL") "LOCAL" else StreamValidator.detectSourceType(resolvedUrl, inputMode)
                        onSave(
                            AudioFileEntity(
                                id = existing?.id ?: 0L,
                                categoryId = existing?.categoryId ?: categoryId,
                                title = title.trim(),
                                artistOrReciter = reciter.trim(),
                                albumOrSurah = album.trim(),
                                coverPath = coverPath,
                                audioPath = if (inputMode == "LOCAL") audioPath else "",
                                fileSizeBytes = if (inputMode == "LOCAL") sizeBytes else 0L,
                                accessType = accessType,
                                sourceType = detected,
                                audioUrl = resolvedUrl,
                                downloadEnabled = downloadEnabled,
                                downloadAccessType = downloadAccessType
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("حفظ الملف الصوتي", fontWeight = FontWeight.Black) }
            }
        }
    }
}

@Composable
fun BookEditorScreen(
    categoryId: Long,
    existing: BookEntity?,
    activeUpload: UploadProgressState?,
    onImportMedia: (Uri, String, (MediaFileEntity) -> Unit) -> Unit,
    onCancelUpload: () -> Unit,
    onSave: (BookEntity) -> Unit,
    onBack: () -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var author by remember(existing) { mutableStateOf(existing?.author ?: "") }
    var desc by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var filePath by remember(existing) { mutableStateOf(existing?.filePath ?: "") }
    var coverPath by remember(existing) { mutableStateOf(existing?.coverPath ?: "") }
    var sizeBytes by remember(existing) { mutableStateOf(existing?.fileSizeBytes ?: 0L) }
    var accessType by remember(existing) { mutableStateOf(existing?.accessType ?: "FREE") }
    var downloadEnabled by remember(existing) { mutableStateOf(existing?.downloadEnabled ?: true) }
    var downloadAccessType by remember(existing) { mutableStateOf(existing?.downloadAccessType ?: "INHERIT") }

    val pdfPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onImportMedia(it, "books") { m -> filePath = m.relativePath; sizeBytes = m.sizeBytes } }
    }
    val coverPick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onImportMedia(it, "posters") { m -> coverPath = m.relativePath } }
    }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(title = "إضافة كتاب / إصدار ثقافي", subtitle = "مكتبة الكتب والمجلات", onBack = onBack)
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                activeUpload?.let { UploadProgressCard(it, onCancelUpload) }
                BlueHeaderFormCard(title = "تفاصيل الكتاب", icon = Icons.Default.MenuBook, requiredMark = true) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان الكتاب *") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("المؤلف") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("نبذة عن الكتاب") }, colors = abotalalLightFieldColors(), minLines = 3, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { pdfPick.launch(arrayOf("application/pdf")) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (filePath.isBlank()) "اختيار ملف PDF" else "✓ ملف الكتاب جاهز")
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { coverPick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (coverPath.isBlank()) "صورة الغلاف" else "✓ الغلاف جاهز")
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = accessType == "FREE", onClick = { accessType = "FREE" }, label = { Text("مجاني") })
                        FilterChip(selected = accessType == "PAID", onClick = { accessType = "PAID" }, label = { Text("مدفوع") })
                    }
                    Spacer(Modifier.height(10.dp))
                    DownloadControlInlineSection(
                        downloadEnabled = downloadEnabled,
                        downloadAccessType = downloadAccessType,
                        onToggleEnabled = { downloadEnabled = it },
                        onSelectAccessType = { downloadAccessType = it }
                    )
                }
                Button(
                    onClick = {
                        if (title.isBlank()) return@Button
                        onSave(
                            BookEntity(
                                id = existing?.id ?: 0L,
                                categoryId = existing?.categoryId ?: categoryId,
                                title = title.trim(),
                                author = author.trim(),
                                description = desc.trim(),
                                coverPath = coverPath,
                                filePath = filePath,
                                fileSizeBytes = sizeBytes,
                                accessType = accessType,
                                downloadEnabled = downloadEnabled,
                                downloadAccessType = downloadAccessType
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("حفظ الكتاب", fontWeight = FontWeight.Black) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppEditorScreen(
    categoryId: Long,
    existing: AndroidAppEntity?,
    activeUpload: UploadProgressState?,
    resolveLocalFile: (String) -> File? = { null },
    onImportMedia: (Uri, String, (MediaFileEntity) -> Unit) -> Unit,
    onExtractApkInfo: (String, (ApkExtractedMetadata) -> Unit) -> Unit = { _, _ -> },
    onCancelUpload: () -> Unit,
    onSave: (AndroidAppEntity) -> Unit,
    onBack: () -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var packageName by remember(existing) { mutableStateOf(existing?.packageName ?: "") }
    var version by remember(existing) { mutableStateOf(existing?.versionName ?: "1.0") }
    var versionCode by remember(existing) { mutableIntStateOf(existing?.versionCode ?: 1) }
    var subCategory by remember(existing) {
        mutableStateOf(
            existing?.subCategory?.takeIf { it in AbotalalRepository.APP_SUBCATEGORIES }
                ?: AbotalalRepository.APP_SUBCATEGORIES.last()
        )
    }
    var dev by remember(existing) { mutableStateOf(existing?.developer ?: "") }
    var desc by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var changelog by remember(existing) { mutableStateOf(existing?.changelog ?: "") }
    var hasUpdate by remember(existing) { mutableStateOf(existing?.hasUpdate ?: false) }
    var accessType by remember(existing) { mutableStateOf(existing?.accessType ?: "FREE") }
    var downloadEnabled by remember(existing) { mutableStateOf(existing?.downloadEnabled ?: true) }
    var downloadAccessType by remember(existing) { mutableStateOf(existing?.downloadAccessType ?: "INHERIT") }
    var filePath by remember(existing) { mutableStateOf(existing?.filePath ?: "") }
    var iconPath by remember(existing) { mutableStateOf(existing?.iconPath ?: "") }
    var sizeBytes by remember(existing) { mutableLongStateOf(existing?.fileSizeBytes ?: 0L) }
    var screenshots by remember(existing) {
        mutableStateOf(
            runCatching { Json.decodeFromString<List<String>>(existing?.screenshotsJson ?: "[]") }.getOrDefault(emptyList())
        )
    }

    val apkPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            onImportMedia(it, "apks") { m ->
                filePath = m.relativePath
                sizeBytes = m.sizeBytes
                onExtractApkInfo(m.relativePath) { meta ->
                    if (meta.appName.isNotBlank()) name = meta.appName
                    if (meta.packageName.isNotBlank()) packageName = meta.packageName
                    if (meta.versionName.isNotBlank()) version = meta.versionName
                    versionCode = meta.versionCode
                    if (meta.fileSizeBytes > 0L) sizeBytes = meta.fileSizeBytes
                    if (meta.extractedIconRelativePath.isNotBlank()) iconPath = meta.extractedIconRelativePath
                    if (existing != null && meta.versionCode > existing.versionCode) {
                        hasUpdate = true
                    }
                }
            }
        }
    }
    val iconPick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onImportMedia(it, "posters") { m -> iconPath = m.relativePath } }
    }
    val screenshotsPick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        uris.forEach { uri ->
            onImportMedia(uri, "posters") { m -> screenshots = (screenshots + m.relativePath).distinct() }
        }
    }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(title = if (existing == null) "إضافة تطبيق Android للمتجر" else "تحديث / تعديل تطبيق", subtitle = "استخراج تلقائي للأيقونة والإصدار والحجم", onBack = onBack)
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                activeUpload?.let { UploadProgressCard(it, onCancelUpload) }

                BlueHeaderFormCard(title = "ملف APK والاستخراج التلقائي", icon = Icons.Default.Android, requiredMark = true) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        ContentPosterImage(iconPath, name.ifBlank { "أيقونة" }, resolveLocalFile, Modifier.size(64.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { apkPick.launch(arrayOf("application/vnd.android.package-archive", "*/*")) },
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (filePath.isBlank()) "اختيار ملف APK (استخراج تلقائي)" else "تحديث ملف APK")
                            }
                            if (filePath.isNotBlank()) {
                                Text(
                                    text = "الحجم: ${formatBytes(sizeBytes)} • الكود: v$version ($versionCode)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSuccess,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { iconPick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (iconPath.isBlank()) "تحديد أيقونة يدوياً" else "✓ الأيقونة جاهزة")
                    }
                }

                BlueHeaderFormCard(title = "معلومات المتجر والتصنيف الفرعي", icon = Icons.Default.Store) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم التطبيق *") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = packageName, onValueChange = { packageName = it }, label = { Text("معرّف الحزمة (Package Name)") }, colors = abotalalLightFieldColors(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = version, onValueChange = { version = it }, label = { Text("الإصدار") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = dev, onValueChange = { dev = it }, label = { Text("المطور") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("التصنيف في متجر الاستراحة:", style = MaterialTheme.typography.labelMedium, color = InkDark, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AbotalalRepository.APP_SUBCATEGORIES.forEach { cat ->
                            FilterChip(selected = subCategory == cat, onClick = { subCategory = cat }, label = { Text(cat) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("الوصف الكامل للمستخدمين") }, colors = abotalalLightFieldColors(), minLines = 3, modifier = Modifier.fillMaxWidth())
                }

                BlueHeaderFormCard(title = "لقطات الشاشة والتحديثات والصلاحية", icon = Icons.Default.Collections) {
                    OutlinedButton(
                        onClick = { screenshotsPick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("إضافة لقطات شاشة (${screenshots.size})")
                    }
                    if (screenshots.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(screenshots) { shot ->
                                ContentPosterImage(shot, "لقطة شاشة", resolveLocalFile, Modifier.size(92.dp, 148.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("إظهار شارة «تحديث جديد متاح»", color = InkDark, fontWeight = FontWeight.Bold)
                        Switch(checked = hasUpdate, onCheckedChange = { hasUpdate = it })
                    }
                    OutlinedTextField(
                        value = changelog,
                        onValueChange = { changelog = it },
                        label = { Text("ملاحظات التحديث (Changelog)") },
                        colors = abotalalLightFieldColors(),
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = accessType == "FREE", onClick = { accessType = "FREE" }, label = { Text("مجاني") })
                        FilterChip(selected = accessType == "PAID", onClick = { accessType = "PAID" }, label = { Text("مدفوع") })
                    }
                    Spacer(Modifier.height(10.dp))
                    DownloadControlInlineSection(
                        downloadEnabled = downloadEnabled,
                        downloadAccessType = downloadAccessType,
                        onToggleEnabled = { downloadEnabled = it },
                        onSelectAccessType = { downloadAccessType = it }
                    )
                }

                Button(
                    onClick = {
                        if (name.isBlank()) return@Button
                        onSave(
                            AndroidAppEntity(
                                id = existing?.id ?: 0L,
                                categoryId = existing?.categoryId ?: categoryId,
                                name = name.trim(),
                                packageName = packageName.trim(),
                                versionName = version.trim().ifBlank { "1.0" },
                                versionCode = versionCode,
                                subCategory = subCategory,
                                developer = dev.trim(),
                                description = desc.trim(),
                                iconPath = iconPath,
                                filePath = filePath,
                                fileSizeBytes = sizeBytes,
                                screenshotsJson = Json.encodeToString(screenshots),
                                changelog = changelog.trim(),
                                hasUpdate = hasUpdate,
                                accessType = accessType,
                                downloadCount = existing?.downloadCount ?: 0L,
                                downloadEnabled = downloadEnabled,
                                downloadAccessType = downloadAccessType
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("حفظ في متجر التطبيقات", fontWeight = FontWeight.Black) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadControlInlineSection(
    downloadEnabled: Boolean,
    downloadAccessType: String,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectAccessType: (String) -> Unit
) {
    Surface(
        color = RoyalBlue.copy(alpha = 0.06f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = RoyalBlueDeep, modifier = Modifier.size(18.dp))
                    Text("زر التحميل للمشاهدين", color = InkDark, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleSmall)
                }
                Switch(checked = downloadEnabled, onCheckedChange = onToggleEnabled)
            }
            if (downloadEnabled) {
                Text("صلاحية التحميل لهذا المحتوى:", color = InkMuted, style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        "INHERIT" to "الافتراضي",
                        "FREE" to "مجاني",
                        "PAID" to "مدفوع",
                        "DISABLED" to "معطّل"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = downloadAccessType == key,
                            onClick = { onSelectAccessType(key) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
    }
}
