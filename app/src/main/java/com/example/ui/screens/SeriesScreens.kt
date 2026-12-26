package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.EpisodeEntity
import com.example.data.db.MediaFileEntity
import com.example.data.db.SeasonEntity
import com.example.data.db.SeriesEntity
import com.example.data.model.EpisodeDisplayConfig
import com.example.data.repository.AbotalalRepository
import com.example.media.StreamCheckResult
import com.example.media.StreamValidator
import com.example.media.UploadProgressState
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.util.formatBytes
import com.example.ui.viewmodel.BatchEpisodeUploadItem
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeriesEditorScreen(
    categoryId: Long,
    existingSeries: SeriesEntity?,
    activeUpload: UploadProgressState?,
    resolveLocalFile: (String) -> File?,
    onImportMedia: (Uri, String, (MediaFileEntity) -> Unit) -> Unit,
    onCancelUpload: () -> Unit,
    onSave: (SeriesEntity) -> Unit,
    onBack: () -> Unit
) {
    var title by remember(existingSeries) { mutableStateOf(existingSeries?.title ?: "") }
    var originalTitle by remember(existingSeries) { mutableStateOf(existingSeries?.originalTitle ?: "") }
    var description by remember(existingSeries) { mutableStateOf(existingSeries?.description ?: "") }
    var authors by remember(existingSeries) { mutableStateOf(existingSeries?.authors ?: "") }
    var director by remember(existingSeries) { mutableStateOf(existingSeries?.director ?: "") }
    var castMembers by remember(existingSeries) { mutableStateOf(existingSeries?.castMembers ?: "") }
    var rating by remember(existingSeries) { mutableFloatStateOf(existingSeries?.rating ?: 9.0f) }
    var releaseYear by remember(existingSeries) { mutableStateOf(existingSeries?.releaseYear?.toString() ?: "2026") }
    var language by remember(existingSeries) { mutableStateOf(existingSeries?.language?.ifBlank { "العربية" } ?: "العربية") }
    var country by remember(existingSeries) { mutableStateOf(existingSeries?.country?.ifBlank { "اليمن" } ?: "اليمن") }
    var genre by remember(existingSeries) { mutableStateOf(existingSeries?.genre?.ifBlank { "دراما تاريخية" } ?: "دراما تاريخية") }
    var subCategory by remember(existingSeries) {
        mutableStateOf(
            existingSeries?.subCategory?.let { raw ->
                AbotalalRepository.SERIES_SUBCATEGORIES.firstOrNull { it == raw || it.endsWith(raw) } ?: AbotalalRepository.SERIES_SUBCATEGORIES[1]
            } ?: AbotalalRepository.SERIES_SUBCATEGORIES[1]
        )
    }
    var translationType by remember(existingSeries) { mutableStateOf(existingSeries?.translationType ?: "مترجم") }
    var isNew by remember(existingSeries) { mutableStateOf(existingSeries?.isNew ?: true) }
    var seasonsCount by remember(existingSeries) { mutableIntStateOf((existingSeries?.seasonsCount ?: 1).coerceAtLeast(1)) }
    var episodeDurationMin by remember(existingSeries) { mutableStateOf((existingSeries?.episodeDurationMin ?: 45).toString()) }
    var firstAirDate by remember(existingSeries) { mutableStateOf(existingSeries?.firstAirDate ?: "") }
    var posterPath by remember(existingSeries) { mutableStateOf(existingSeries?.posterPath ?: "") }
    var coverPath by remember(existingSeries) { mutableStateOf(existingSeries?.coverPath ?: "") }
    var extraImages by remember(existingSeries) {
        mutableStateOf(
            runCatching { Json.decodeFromString<List<String>>(existingSeries?.extraImagesJson ?: "[]") }.getOrDefault(emptyList())
        )
    }
    var selectedGenres by remember(existingSeries) {
        mutableStateOf(
            runCatching { Json.decodeFromString<List<String>>(existingSeries?.genresJson ?: "[]") }
                .getOrDefault(emptyList())
                .ifEmpty { listOf("دراما") }
        )
    }
    var status by remember(existingSeries) { mutableStateOf(existingSeries?.status ?: "مستمر") }
    var accessType by remember(existingSeries) { mutableStateOf(existingSeries?.accessType ?: "FREE") }
    var youtubePlaylistUrl by remember(existingSeries) { mutableStateOf(existingSeries?.youtubePlaylistUrl ?: "") }
    var playlistAutoSyncEnabled by remember(existingSeries) { mutableStateOf(existingSeries?.playlistAutoSyncEnabled ?: false) }
    var downloadEnabled by remember(existingSeries) { mutableStateOf(existingSeries?.downloadEnabled ?: true) }
    var downloadAccessType by remember(existingSeries) { mutableStateOf(existingSeries?.downloadAccessType ?: "INHERIT") }

    val posterPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onImportMedia(it, "posters") { m -> posterPath = m.relativePath } }
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onImportMedia(it, "posters") { m -> coverPath = m.relativePath } }
    }
    val extraPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        uris.forEach { uri ->
            onImportMedia(uri, "posters") { m -> extraImages = extraImages + m.relativePath }
        }
    }

    var langExpanded by remember { mutableStateOf(false) }
    var countryExpanded by remember { mutableStateOf(false) }
    var subCatExpanded by remember { mutableStateOf(false) }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(
                title = if (existingSeries == null) "إضافة مسلسل جديد" else "تعديل: ${existingSeries.title}",
                subtitle = "أضف تفاصيل المسلسل بكل سهولة",
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                activeUpload?.let { UploadProgressCard(it, onCancelUpload) }

                // Top Row Matching Screenshot 4: Poster Preview Card + Title & Details
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Poster Box
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = IceCardSurface,
                        border = BorderStroke(1.dp, IceBorder),
                        shadowElevation = 4.dp,
                        modifier = Modifier.width(136.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(176.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(DeepNavyCard)
                                    .clickable { posterPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                            ) {
                                ContentPosterImage(
                                    relativePath = posterPath,
                                    contentDescription = "بوستر المسلسل",
                                    resolveLocalFile = resolveLocalFile,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    color = CinemaRed,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.Default.Photo, contentDescription = null, tint = CrispWhite, modifier = Modifier.size(12.dp))
                                        Text("تغيير الصورة", style = MaterialTheme.typography.labelSmall, color = CrispWhite, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = { posterPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier.fillMaxWidth().height(36.dp)
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("اختر صورة", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }

                    // Name & Details Column
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BlueHeaderFormCard(title = "اسم المسلسل", icon = Icons.Default.Edit, requiredMark = true) {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                placeholder = { Text("مثال: قيامة عثمان") },
                                colors = abotalalLightFieldColors(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("series_title_input")
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = originalTitle,
                                onValueChange = { originalTitle = it },
                                placeholder = { Text("الاسم الأصلي (اختياري)") },
                                colors = abotalalLightFieldColors(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        BlueHeaderFormCard(title = "تفاصيل المسلسل", icon = Icons.Default.Description) {
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                placeholder = { Text("قصة المسلسل وتفاصيله...") },
                                colors = abotalalLightFieldColors(),
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Row: Authors + Interactive Star Rating
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    BlueHeaderFormCard(title = "المؤلفين", icon = Icons.Default.People, modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = authors,
                            onValueChange = { authors = it },
                            placeholder = { Text("اسم المؤلف") },
                            colors = abotalalLightFieldColors(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    BlueHeaderFormCard(title = "التقييم (${String.format("%.1f", rating)})", icon = Icons.Default.Star, modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val activeStars = (rating / 2f).toInt().coerceIn(1, 5)
                            (1..5).forEach { starIdx ->
                                IconButton(
                                    onClick = { rating = (starIdx * 2f).coerceAtMost(9.8f) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = "تقييم $starIdx",
                                        tint = if (starIdx <= activeStars) RoyalGoldBright else Color(0xFFCBD5E1),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Row: Release Year + Language Dropdown
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    BlueHeaderFormCard(title = "عام الإصدار", icon = Icons.Default.CalendarMonth, modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = releaseYear,
                            onValueChange = { releaseYear = it },
                            colors = abotalalLightFieldColors(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    BlueHeaderFormCard(title = "اللغة", icon = Icons.Default.Language, modifier = Modifier.weight(1f)) {
                        Box {
                            OutlinedButton(onClick = { langExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(language, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(expanded = langExpanded, onDismissRequest = { langExpanded = false }) {
                                listOf("العربية", "التركية", "الهندية", "الإنجليزية", "الكورية", "اليابانية").forEach { l ->
                                    DropdownMenuItem(text = { Text(l) }, onClick = { language = l; langExpanded = false })
                                }
                            }
                        }
                    }
                }

                // Row: Country Dropdown + Sub-category Dropdown (Yemeni, Arabic, Turkish, Indian, Foreign, Historical)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    BlueHeaderFormCard(title = "الدولة", icon = Icons.Default.Flag, modifier = Modifier.weight(1f)) {
                        Box {
                            OutlinedButton(onClick = { countryExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(country, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(expanded = countryExpanded, onDismissRequest = { countryExpanded = false }) {
                                listOf("اليمن", "سوريا", "مصر", "تركيا", "السعودية", "الخليج", "الهند", "أمريكا", "بريطانيا", "أخرى").forEach { c ->
                                    DropdownMenuItem(text = { Text(c) }, onClick = { country = c; countryExpanded = false })
                                }
                            }
                        }
                    }

                    BlueHeaderFormCard(title = "قسم المسلسل", icon = Icons.Default.Category, modifier = Modifier.weight(1f)) {
                        Box {
                            OutlinedButton(onClick = { subCatExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(subCategory, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(expanded = subCatExpanded, onDismissRequest = { subCatExpanded = false }) {
                                AbotalalRepository.SERIES_SUBCATEGORIES.forEach { sc ->
                                    DropdownMenuItem(text = { Text(sc) }, onClick = { subCategory = sc; subCatExpanded = false })
                                }
                            }
                        }
                    }
                }

                // Translation, New Flag, Access & Status
                BlueHeaderFormCard(title = "الترجمة والحالة ونوع المشاهدة", icon = Icons.Default.Translate) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("مترجم", "مدبلج", "أصلي").forEach { t ->
                            FilterChip(selected = translationType == t, onClick = { translationType = t }, label = { Text(t) })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("مستمر", "مكتمل", "متوقف").forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = accessType == "FREE", onClick = { accessType = "FREE" }, label = { Text("مجاني") })
                            FilterChip(selected = accessType == "PAID", onClick = { accessType = "PAID" }, label = { Text("مدفوع") })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("علامة جديد", color = InkDark, fontWeight = FontWeight.Bold)
                            Switch(checked = isNew, onCheckedChange = { isNew = it })
                        }
                    }
                }

                // Seasons Card (+ / - Stepper matching Screenshot 4)
                BlueHeaderFormCard(title = "الأجزاء (المواسم)", icon = Icons.Default.Layers) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("عدد الأجزاء:", color = InkDark, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilledIconButton(
                                onClick = { seasonsCount = (seasonsCount - 1).coerceAtLeast(1) },
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = RoyalBlue),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "إنقاص", tint = CrispWhite)
                            }
                            Text(
                                text = "$seasonsCount",
                                style = MaterialTheme.typography.titleLarge,
                                color = InkDark,
                                fontWeight = FontWeight.Black
                            )
                            FilledIconButton(
                                onClick = { seasonsCount = (seasonsCount + 1).coerceAtMost(30) },
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = RoyalBlue),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "زيادة", tint = CrispWhite)
                            }
                        }
                    }
                }

                // Air times Card (Optional) matching Screenshot 4
                BlueHeaderFormCard(title = "أوقات العرض وبيانات إضافية (اختياري)", icon = Icons.Default.Schedule) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = episodeDurationMin,
                            onValueChange = { episodeDurationMin = it },
                            label = { Text("مدة الحلقة (دقيقة)") },
                            colors = abotalalLightFieldColors(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = firstAirDate,
                            onValueChange = { firstAirDate = it },
                            label = { Text("تاريخ العرض الأول") },
                            placeholder = { Text("2026-03-01") },
                            colors = abotalalLightFieldColors(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = director, onValueChange = { director = it }, label = { Text("المخرج") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = castMembers, onValueChange = { castMembers = it }, label = { Text("أبرز الممثلين") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (coverPath.isBlank()) "صورة الغلاف العريض" else "✓ الغلاف جاهز") }
                        OutlinedButton(
                            onClick = { extraPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.weight(1f)
                        ) { Text("صور إضافية (${extraImages.size})") }
                    }
                }

                // Multi-select Genres Card matching Screenshot 4
                BlueHeaderFormCard(title = "تصنيفات المسلسل", icon = Icons.Default.Sell) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val allGenres = listOf("دراما", "أكشن", "تاريخي", "رومانسي", "مغامرات", "كوميدي", "جريمة", "عائلي", "أخرى")
                        allGenres.forEach { g ->
                            val selected = g in selectedGenres
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedGenres = if (selected && selectedGenres.size > 1) selectedGenres - g else if (!selected) selectedGenres + g else selectedGenres
                                    genre = selectedGenres.joinToString(" • ")
                                },
                                leadingIcon = if (selected) { { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) } } else null,
                                label = { Text(g) }
                            )
                        }
                    }
                }

                // YouTube Playlist Option Card
                BlueHeaderFormCard(title = "قائمة تشغيل YouTube (اختياري)", icon = Icons.Default.PlaylistPlay) {
                    Text(
                        "أضف رابط قائمة تشغيل YouTube ليتم جلب الفيديوهات تلقائياً كحلقات رسمية مع إشعارات عند إضافة أي فيديو جديد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = youtubePlaylistUrl,
                        onValueChange = { youtubePlaylistUrl = it },
                        placeholder = { Text("https://www.youtube.com/playlist?list=PL...") },
                        label = { Text("رابط قائمة تشغيل YouTube") },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("series_yt_playlist_input")
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("مزامنة تلقائية وإشعار بالحلقات الجديدة", color = InkDark, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(checked = playlistAutoSyncEnabled, onCheckedChange = { playlistAutoSyncEnabled = it })
                    }
                }

                // Download Control Card
                BlueHeaderFormCard(title = "التحكم في زر التحميل لهذا المسلسل", icon = Icons.Default.Download) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تفعيل زر التحميل للمستخدمين", color = InkDark, fontWeight = FontWeight.Bold)
                        Switch(checked = downloadEnabled, onCheckedChange = { downloadEnabled = it })
                    }
                    if (downloadEnabled) {
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "INHERIT" to "حسب إعداد الإدارة",
                                "FREE" to "تحميل مجاني",
                                "PAID" to "مدفوع (مشتركين فقط)",
                                "DISABLED" to "معطّل"
                            ).forEach { (key, label) ->
                                FilterChip(
                                    selected = downloadAccessType == key,
                                    onClick = { downloadAccessType = key },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }

                // Bottom Save & Cancel Action Pills matching Screenshot 4
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onBack,
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("إلغاء", fontWeight = FontWeight.Black)
                    }

                    Button(
                        onClick = {
                            if (title.isBlank()) return@Button
                            val finalGenres = selectedGenres.ifEmpty { listOf(genre.ifBlank { "دراما" }) }
                            onSave(
                                SeriesEntity(
                                    id = existingSeries?.id ?: 0L,
                                    categoryId = existingSeries?.categoryId ?: categoryId,
                                    title = title.trim(),
                                    originalTitle = originalTitle.trim(),
                                    description = description.trim(),
                                    authors = authors.trim(),
                                    director = director.trim(),
                                    castMembers = castMembers.trim(),
                                    rating = rating,
                                    releaseYear = releaseYear.toIntOrNull() ?: 2026,
                                    language = language.trim(),
                                    country = country.trim(),
                                    genre = finalGenres.joinToString(" • "),
                                    seasonsCount = seasonsCount,
                                    posterPath = posterPath,
                                    coverPath = coverPath,
                                    extraImagesJson = Json.encodeToString(extraImages),
                                    status = status,
                                    accessType = accessType,
                                    isVisible = existingSeries?.isVisible ?: true,
                                    viewCount = existingSeries?.viewCount ?: 0L,
                                    subCategory = subCategory,
                                    translationType = translationType,
                                    isNew = isNew,
                                    episodeDurationMin = episodeDurationMin.toIntOrNull() ?: 45,
                                    firstAirDate = firstAirDate.trim(),
                                    genresJson = Json.encodeToString(finalGenres),
                                    youtubePlaylistUrl = youtubePlaylistUrl.trim(),
                                    playlistAutoSyncEnabled = playlistAutoSyncEnabled,
                                    playlistLastSyncAt = existingSeries?.playlistLastSyncAt ?: 0L,
                                    downloadEnabled = downloadEnabled,
                                    downloadAccessType = downloadAccessType
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1.3f).height(52.dp).testTag("save_series_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("حفظ المسلسل", fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

/**
 * Matches Screenshot 1: Luxury Series Details Screen inside Android App
 */
@Composable
fun SeriesDetailPreviewScreen(
    series: SeriesEntity,
    seasons: List<SeasonEntity>,
    episodes: List<EpisodeEntity>,
    similarSeries: List<SeriesEntity>,
    episodeDisplayConfig: EpisodeDisplayConfig = EpisodeDisplayConfig(),
    resolveLocalFile: (String) -> File?,
    onPlayEpisode: (String, String, Boolean, String) -> Unit,
    onManageSeasons: () -> Unit,
    onEditSeries: () -> Unit,
    onOpenSeries: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onHome: () -> Unit,
    onBack: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0=الحلقات, 1=تفاصيل, 2=صور, 3=معلومات إضافية
    var selectedSeasonId by remember(seasons) { mutableStateOf(seasons.firstOrNull()?.id ?: 0L) }
    val seasonEps = remember(episodes, selectedSeasonId) {
        episodes.filter { selectedSeasonId == 0L || it.seasonId == selectedSeasonId }.sortedBy { it.episodeNumber }
    }
    val extraImages = remember(series.extraImagesJson) {
        runCatching { Json.decodeFromString<List<String>>(series.extraImagesJson) }.getOrDefault(emptyList())
    }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(
                title = null,
                subtitle = series.subCategory,
                onBack = onBack,
                onSearch = onOpenSearch,
                onHome = onHome
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Hero Backdrop + Pagination Dots + Watch Now Button (Matches Screenshot 1 Top)
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    ) {
                        ContentPosterImage(
                            relativePath = series.coverPath.ifBlank { series.posterPath },
                            contentDescription = series.title,
                            resolveLocalFile = resolveLocalFile,
                            fallbackDrawable = R.drawable.img_hero_lounge,
                            cornerRadius = 0.dp,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, RoyalBlueDeep.copy(alpha = 0.85f))
                                    )
                                )
                        )

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                repeat(5) { idx ->
                                    Box(
                                        modifier = Modifier
                                            .size(if (idx == 0) 10.dp else 7.dp)
                                            .clip(CircleShape)
                                            .background(if (idx == 0) CinemaRed else CrispWhite.copy(alpha = 0.8f))
                                    )
                                }
                            }

                            val firstEp = seasonEps.firstOrNull() ?: episodes.firstOrNull()
                            Button(
                                onClick = {
                                    if (firstEp != null) {
                                        val src = firstEp.videoUrl.ifBlank { firstEp.videoPath }
                                        val isLocal = firstEp.videoUrl.isBlank() && firstEp.videoPath.isNotBlank()
                                        if (src.isNotBlank()) onPlayEpisode("${series.title} — ح${firstEp.episodeNumber}", src, isLocal, firstEp.subtitlePath)
                                    } else {
                                        onManageSeasons()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (firstEp != null) "مشاهدة الآن" else "إضافة حلقات", fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }

                // 2. Deep Royal Blue Metadata Card (Matches Screenshot 1 Center Block)
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = RoyalBlueDeep,
                        border = BorderStroke(1.dp, RoyalBlueBright.copy(alpha = 0.5f)),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                                ContentPosterImage(
                                    relativePath = series.posterPath,
                                    contentDescription = series.title,
                                    resolveLocalFile = resolveLocalFile,
                                    modifier = Modifier
                                        .size(width = 104.dp, height = 148.dp)
                                        .border(1.5.dp, CrispWhite.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                )

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = series.title,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = CrispWhite,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Star, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = "${String.format("%.1f", series.rating)}/10",
                                                color = RoyalGoldBright,
                                                fontWeight = FontWeight.Black,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPillBadge(series.translationType, RoyalBlueBright)
                                        if (series.isNew) StatusPillBadge("جديد", CinemaRed)
                                        AccessTypeBadge(series.accessType)
                                    }

                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = series.description.ifBlank { "مسلسل مميز متوفر عبر استراحة ABOTALAL TV." },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SoftSilver,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // 5-Item Horizontal Metadata Bar (Seasons, Genre, Country, Language, Year)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = DeepNavyCard.copy(alpha = 0.72f)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    MetaTile("المواسم", "${series.seasonsCount}")
                                    MetaTile("النوع", series.genre.substringBefore("•").ifBlank { "دراما" })
                                    MetaTile("الدولة", series.country.ifBlank { "-" })
                                    MetaTile("اللغة", series.language.ifBlank { "العربية" })
                                    MetaTile("العام", "${series.releaseYear}")
                                }
                            }

                            if (series.authors.isNotBlank()) {
                                Text(
                                    text = "المؤلفون: ${series.authors}  |  الأجزاء: ${series.seasonsCount}  |  القسم: ${series.subCategory}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrispWhite
                                )
                            }

                            // Action Pills Row
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                val firstEp = seasonEps.firstOrNull() ?: episodes.firstOrNull()
                                Button(
                                    onClick = {
                                        if (firstEp != null) {
                                            val src = firstEp.videoUrl.ifBlank { firstEp.videoPath }
                                            val isLocal = firstEp.videoUrl.isBlank() && firstEp.videoPath.isNotBlank()
                                            if (src.isNotBlank()) onPlayEpisode("${series.title} — ح${firstEp.episodeNumber}", src, isLocal, firstEp.subtitlePath)
                                        }
                                    },
                                    enabled = firstEp != null,
                                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("▶ مشاهدة الآن", fontWeight = FontWeight.Black, maxLines = 1) }

                                Button(
                                    onClick = onManageSeasons,
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlueBright),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("الحلقات", fontWeight = FontWeight.Bold, maxLines = 1) }

                                OutlinedButton(
                                    onClick = onEditSeries,
                                    border = BorderStroke(1.dp, CrispWhite.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = CrispWhite, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // 3. 4 Pill Tabs matching Screenshot 1
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val tabs = listOf("الحلقات", "تفاصيل المسلسل", "صور وفيديوهات", "معلومات إضافية")
                        items(tabs.indices.toList()) { idx ->
                            val selected = activeTab == idx
                            Surface(
                                onClick = { activeTab = idx },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) CinemaRed else IceCardSurface,
                                border = BorderStroke(1.dp, if (selected) CinemaRed else IceBorder),
                                shadowElevation = 3.dp
                            ) {
                                Text(
                                    text = tabs[idx],
                                    color = if (selected) CrispWhite else InkDark,
                                    fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }

                // 4. Tab Content
                when (activeTab) {
                    0 -> {
                        if (seasons.size > 1) {
                            item {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(seasons, key = { it.id }) { s ->
                                        FilterChip(
                                            selected = selectedSeasonId == s.id,
                                            onClick = { selectedSeasonId = s.id },
                                            label = { Text(s.title) }
                                        )
                                    }
                                }
                            }
                        }

                        // Horizontal "الحلقات المتاحة" Strip inside Royal Blue Container (Screenshot 1)
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = RoyalBlueDeep,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("الحلقات المتاحة (${seasonEps.size})", style = MaterialTheme.typography.titleMedium, color = CrispWhite, fontWeight = FontWeight.Black)
                                        TextButton(onClick = onManageSeasons) {
                                            Text("+ إضافة / إدارة الحلقات", color = RoyalGoldBright)
                                        }
                                    }

                                    if (seasonEps.isEmpty()) {
                                        Text("لا توجد حلقات في هذا الموسم بعد — اضغط إدارة الحلقات لإضافة حلقة بالرفع أو بالرابط.", color = SoftSilver, style = MaterialTheme.typography.bodySmall)
                                    } else {
                                        val spacingDp = episodeDisplayConfig.spacingPx.coerceIn(6, 24).dp
                                        val cardWidthDp = when (episodeDisplayConfig.cardSize) {
                                            "SMALL" -> 126.dp
                                            "LARGE" -> 186.dp
                                            else -> 152.dp
                                        }
                                        val thumbHeightDp = when (episodeDisplayConfig.cardSize) {
                                            "SMALL" -> 76.dp
                                            "LARGE" -> 114.dp
                                            else -> 92.dp
                                        }

                                        @Composable
                                        fun EpisodeGridTile(ep: EpisodeEntity, tileModifier: Modifier) {
                                            val src = ep.videoUrl.ifBlank { ep.videoPath }
                                            val isLocal = ep.videoUrl.isBlank() && ep.videoPath.isNotBlank()
                                            Surface(
                                                onClick = {
                                                    if (src.isNotBlank()) onPlayEpisode("${series.title} — الحلقة ${ep.episodeNumber}", src, isLocal, ep.subtitlePath)
                                                },
                                                shape = RoundedCornerShape(14.dp),
                                                color = DeepNavyCard,
                                                border = BorderStroke(1.dp, RoyalBlueBright.copy(alpha = 0.5f)),
                                                modifier = tileModifier
                                            ) {
                                                Column {
                                                    Box(modifier = Modifier.fillMaxWidth().height(thumbHeightDp)) {
                                                        ContentPosterImage(
                                                            relativePath = ep.thumbnailPath.ifBlank { series.posterPath },
                                                            contentDescription = ep.title,
                                                            resolveLocalFile = resolveLocalFile,
                                                            cornerRadius = 0.dp,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                        Box(
                                                            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(Icons.Default.PlayCircleFilled, contentDescription = "تشغيل", tint = CrispWhite, modifier = Modifier.size(34.dp))
                                                        }
                                                        Surface(
                                                            color = CinemaRed,
                                                            shape = RoundedCornerShape(6.dp),
                                                            modifier = Modifier.align(Alignment.TopEnd).padding(5.dp)
                                                        ) {
                                                            Text(ep.sourceType, color = CrispWhite, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                                        }
                                                    }
                                                    Column(modifier = Modifier.padding(8.dp)) {
                                                        Text("الحلقة ${ep.episodeNumber}", style = MaterialTheme.typography.labelLarge, color = RoyalGoldBright, fontWeight = FontWeight.Black)
                                                        Text(ep.title, style = MaterialTheme.typography.bodySmall, color = CrispWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                            }
                                        }

                                        when (episodeDisplayConfig.layoutMode) {
                                            "VERTICAL" -> {
                                                Column(verticalArrangement = Arrangement.spacedBy(spacingDp)) {
                                                    seasonEps.forEach { ep ->
                                                        val src = ep.videoUrl.ifBlank { ep.videoPath }
                                                        val isLocal = ep.videoUrl.isBlank() && ep.videoPath.isNotBlank()
                                                        Surface(
                                                            onClick = {
                                                                if (src.isNotBlank()) onPlayEpisode("${series.title} — الحلقة ${ep.episodeNumber}", src, isLocal, ep.subtitlePath)
                                                            },
                                                            shape = RoundedCornerShape(14.dp),
                                                            color = DeepNavyCard,
                                                            border = BorderStroke(1.dp, RoyalBlueBright.copy(alpha = 0.45f)),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                                Box(modifier = Modifier.size(width = 112.dp, height = thumbHeightDp * 0.8f).clip(RoundedCornerShape(10.dp))) {
                                                                    ContentPosterImage(
                                                                        relativePath = ep.thumbnailPath.ifBlank { series.posterPath },
                                                                        contentDescription = ep.title,
                                                                        resolveLocalFile = resolveLocalFile,
                                                                        cornerRadius = 0.dp,
                                                                        modifier = Modifier.fillMaxSize()
                                                                    )
                                                                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
                                                                        Icon(Icons.Default.PlayCircleFilled, contentDescription = null, tint = CrispWhite, modifier = Modifier.size(28.dp))
                                                                    }
                                                                }
                                                                Spacer(Modifier.width(10.dp))
                                                                Column(modifier = Modifier.weight(1f)) {
                                                                    Text("الحلقة ${ep.episodeNumber}: ${ep.title}", color = CrispWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                                                                    Text("${ep.qualityLabel} • ${ep.sourceType}", color = RoyalGoldBright, style = MaterialTheme.typography.labelSmall)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            "GRID" -> {
                                                val cols = episodeDisplayConfig.columnsCount.coerceIn(1, 5)
                                                Column(verticalArrangement = Arrangement.spacedBy(spacingDp)) {
                                                    seasonEps.chunked(cols).forEach { rowEps ->
                                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacingDp)) {
                                                            rowEps.forEach { ep ->
                                                                EpisodeGridTile(ep, Modifier.weight(1f))
                                                            }
                                                            repeat(cols - rowEps.size) {
                                                                Spacer(Modifier.weight(1f))
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            else -> {
                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(spacingDp)) {
                                                    items(seasonEps, key = { it.id }) { ep ->
                                                        EpisodeGridTile(ep, Modifier.width(cardWidthDp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        item {
                            LightCleanCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                Text("القصة الكاملة", style = MaterialTheme.typography.titleMedium, color = RoyalBlueDeep, fontWeight = FontWeight.Black)
                                Spacer(Modifier.height(6.dp))
                                Text(series.description.ifBlank { "لا يوجد وصف مسجل." }, color = InkDark)
                                Spacer(Modifier.height(8.dp))
                                Text("المخرج: ${series.director.ifBlank { "-" }}", color = InkMuted)
                                Text("الممثلون: ${series.castMembers.ifBlank { "-" }}", color = InkMuted)
                            }
                        }
                    }
                    2 -> {
                        item {
                            LightCleanCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                Text("معرض الصور (${extraImages.size})", style = MaterialTheme.typography.titleMedium, color = RoyalBlueDeep, fontWeight = FontWeight.Black)
                                Spacer(Modifier.height(8.dp))
                                if (extraImages.isEmpty()) {
                                    Text("لا توجد صور إضافية. أضفها من شاشة تعديل المسلسل.", color = InkMuted)
                                } else {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(extraImages) { path ->
                                            ContentPosterImage(path, series.title, resolveLocalFile, Modifier.size(130.dp, 95.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    3 -> {
                        item {
                            LightCleanCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                Text("معلومات العرض والإحصاءات", style = MaterialTheme.typography.titleMedium, color = RoyalBlueDeep, fontWeight = FontWeight.Black)
                                Spacer(Modifier.height(6.dp))
                                Text("الحالة: ${series.status}", color = InkDark)
                                Text("مدة الحلقة التقديرية: ${series.episodeDurationMin} دقيقة", color = InkDark)
                                Text("تاريخ العرض الأول: ${series.firstAirDate.ifBlank { "-" }}", color = InkDark)
                                Text("إجمالي المشاهدات: ${series.viewCount}", color = InkDark)
                            }
                        }
                    }
                }

                // 5. Similar Series Strip matching Screenshot 1 Bottom Block
                if (similarSeries.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = RoyalBlueDeep,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("مسلسلات مشابهة", style = MaterialTheme.typography.titleMedium, color = RoyalGoldBright, fontWeight = FontWeight.Black)
                                Spacer(Modifier.height(10.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(similarSeries.take(10), key = { it.id }) { sim ->
                                        Surface(
                                            onClick = { onOpenSeries(sim.id) },
                                            shape = RoundedCornerShape(14.dp),
                                            color = DeepNavyCard,
                                            border = BorderStroke(1.dp, RoyalBlueBright.copy(alpha = 0.4f)),
                                            modifier = Modifier.width(120.dp)
                                        ) {
                                            Column {
                                                ContentPosterImage(
                                                    relativePath = sim.posterPath,
                                                    contentDescription = sim.title,
                                                    resolveLocalFile = resolveLocalFile,
                                                    cornerRadius = 0.dp,
                                                    modifier = Modifier.fillMaxWidth().height(152.dp)
                                                )
                                                Text(
                                                    text = sim.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = CrispWhite,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(8.dp)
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
    }
}

@Composable
private fun MetaTile(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.labelLarge, color = CrispWhite, fontWeight = FontWeight.Black, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = SoftSilver)
    }
}

@Composable
fun SeriesManageScreen(
    series: SeriesEntity,
    seasons: List<SeasonEntity>,
    episodes: List<EpisodeEntity>,
    batchUploads: List<BatchEpisodeUploadItem>,
    activeUpload: UploadProgressState?,
    streamCheckResult: StreamCheckResult?,
    onAddSeason: (Int, String) -> Unit,
    onUpdateSeason: (SeasonEntity) -> Unit,
    onDeleteSeason: (SeasonEntity) -> Unit,
    onSaveEpisode: (EpisodeEntity) -> Unit,
    onDeleteEpisode: (EpisodeEntity) -> Unit,
    onImportMedia: (Uri, String, (MediaFileEntity) -> Unit) -> Unit,
    onTestStreamUrl: (String, String) -> Unit,
    onClearStreamCheck: () -> Unit,
    onCancelUpload: () -> Unit,
    onBatchUploadEpisodes: (Long, Int, String, String, List<Uri>) -> Unit,
    onCancelBatch: () -> Unit,
    onOpenFolderImport: (Long, Long) -> Unit = { _, _ -> },
    onSyncYoutubePlaylist: (String) -> Unit = {},
    isSyncingPlaylist: Boolean = false,
    onPlayEpisode: (String, String, Boolean, String) -> Unit,
    onBack: () -> Unit
) {
    var selectedSeasonId by remember(seasons) { mutableStateOf(seasons.firstOrNull()?.id ?: 0L) }
    var showAddSeason by remember { mutableStateOf(false) }
    var editingEpisode by remember { mutableStateOf<EpisodeEntity?>(null) }
    var showAddEpisodeDialog by remember { mutableStateOf(false) }

    val batchVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty() && selectedSeasonId > 0L) {
            val nextEpNum = (episodes.filter { it.seasonId == selectedSeasonId }.maxOfOrNull { it.episodeNumber } ?: 0) + 1
            onBatchUploadEpisodes(selectedSeasonId, nextEpNum, "1080p", series.accessType, uris)
        }
    }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(
                title = series.title,
                subtitle = "إدارة المواسم (${seasons.size}) والحلقات (${episodes.size})",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { showAddSeason = true }) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = "إضافة موسم", tint = RoyalGoldBright)
                    }
                }
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeUpload != null) {
                    item { UploadProgressCard(activeUpload, onCancelUpload) }
                }

                if (batchUploads.isNotEmpty()) {
                    item {
                        CinemaCard(modifier = Modifier.fillMaxWidth(), borderColor = RoyalGold) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("رفع حلقات متعدد (${batchUploads.size})", style = MaterialTheme.typography.titleSmall, color = RoyalGold)
                                TextButton(onClick = onCancelBatch) { Text("إلغاء الكل", color = CinemaRedSoft) }
                            }
                            batchUploads.forEach { item -> UploadProgressCard(item.progress, onCancelBatch) }
                        }
                    }
                }

                item {
                    BlueHeaderFormCard(title = "المواسم (${seasons.size})", icon = Icons.Default.Layers) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { showAddSeason = true }) { Text("+ إضافة موسم جديد") }
                        }
                        seasons.forEach { season ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                FilterChip(
                                    selected = selectedSeasonId == season.id,
                                    onClick = { selectedSeasonId = season.id },
                                    label = { Text("${season.title} (${episodes.count { it.seasonId == season.id }})") },
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onUpdateSeason(season.copy(sortOrder = (season.sortOrder - 1).coerceAtLeast(1))) }) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "تقديم", tint = RoyalBlue)
                                }
                                IconButton(onClick = { onDeleteSeason(season) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف الموسم", tint = CinemaRed)
                                }
                            }
                        }
                    }
                }

                if (selectedSeasonId > 0L) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        onClearStreamCheck()
                                        editingEpisode = null
                                        showAddEpisodeDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("إضافة حلقة (ملف/رابط/YouTube)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    onClick = { batchVideoPicker.launch(arrayOf("video/*", "*/*")) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.UploadFile, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("رفع عدة حلقات")
                                }
                            }
                            OutlinedButton(
                                onClick = { onOpenFolderImport(series.id, selectedSeasonId) },
                                modifier = Modifier.fillMaxWidth().testTag("import_episodes_from_folder_btn")
                            ) {
                                Icon(Icons.Default.FolderCopy, contentDescription = null, tint = RoyalBlue)
                                Spacer(Modifier.width(6.dp))
                                Text("استيراد الحلقات تلقائياً من مجلد الجهاز (SAF)")
                            }
                            if (series.youtubePlaylistUrl.isNotBlank()) {
                                Button(
                                    onClick = { onSyncYoutubePlaylist(series.youtubePlaylistUrl) },
                                    enabled = !isSyncingPlaylist,
                                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                    modifier = Modifier.fillMaxWidth().testTag("sync_youtube_playlist_btn")
                                ) {
                                    if (isSyncingPlaylist) {
                                        CircularProgressIndicator(color = CrispWhite, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.Sync, contentDescription = null)
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (isSyncingPlaylist) "جاري مزامنة قائمة YouTube..." else "مزامنة قائمة تشغيل YouTube الآن",
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }
                }

                val seasonEpisodes = episodes.filter { it.seasonId == selectedSeasonId }.sortedBy { it.episodeNumber }
                if (seasonEpisodes.isEmpty()) {
                    item {
                        EmptySectionCard(Icons.Default.VideoLibrary, "لا توجد حلقات في هذا الموسم", "أضف حلقة برفع ملف أو بلصق رابط مباشر / رابط يوتيوب")
                    }
                } else {
                    items(seasonEpisodes, key = { it.id }) { ep ->
                        val src = ep.videoUrl.ifBlank { ep.videoPath }
                        val isLocal = ep.videoUrl.isBlank() && ep.videoPath.isNotBlank()
                        LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("الحلقة ${ep.episodeNumber}: ${ep.title}", style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Black)
                                        StatusPillBadge(ep.sourceType, RoyalBlue)
                                        AccessTypeBadge(ep.accessType)
                                    }
                                    Text(
                                        text = "${ep.qualityLabel} • ${if (isLocal) formatBytes(ep.fileSizeBytes) else ep.videoUrl.take(40)} • ${ep.viewCount} مشاهدة",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (src.isNotBlank()) {
                                    IconButton(onClick = { onPlayEpisode("${series.title} - ح${ep.episodeNumber}", src, isLocal, ep.subtitlePath) }) {
                                        Icon(Icons.Default.PlayCircleFilled, contentDescription = "تشغيل", tint = EmeraldSuccess, modifier = Modifier.size(30.dp))
                                    }
                                }
                                IconButton(onClick = {
                                    onClearStreamCheck()
                                    editingEpisode = ep
                                    showAddEpisodeDialog = true
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = RoyalBlue)
                                }
                                IconButton(onClick = { onDeleteEpisode(ep) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف", tint = CinemaRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSeason) {
        var num by remember { mutableStateOf(((seasons.maxOfOrNull { it.seasonNumber } ?: 0) + 1).toString()) }
        var sTitle by remember { mutableStateOf("الموسم $num") }
        AlertDialog(
            onDismissRequest = { showAddSeason = false },
            containerColor = IceCardSurface,
            titleContentColor = InkDark,
            textContentColor = InkDark,
            title = { Text("إضافة موسم جديد", fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = num, onValueChange = { num = it }, label = { Text("رقم الموسم") }, colors = abotalalLightFieldColors())
                    OutlinedTextField(value = sTitle, onValueChange = { sTitle = it }, label = { Text("اسم الموسم") }, colors = abotalalLightFieldColors())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddSeason(num.toIntOrNull() ?: 1, sTitle)
                        showAddSeason = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("إضافة") }
            },
            dismissButton = { TextButton(onClick = { showAddSeason = false }) { Text("إلغاء", color = CinemaRed) } }
        )
    }

    if (showAddEpisodeDialog) {
        EpisodeEditorDialog(
            seriesId = series.id,
            seasonId = selectedSeasonId,
            existing = editingEpisode,
            defaultNumber = (episodes.filter { it.seasonId == selectedSeasonId }.maxOfOrNull { it.episodeNumber } ?: 0) + 1,
            streamCheckResult = streamCheckResult,
            onImportMedia = onImportMedia,
            onTestStreamUrl = onTestStreamUrl,
            onSave = {
                onSaveEpisode(it)
                showAddEpisodeDialog = false
            },
            onDismiss = { showAddEpisodeDialog = false }
        )
    }
}

@Composable
private fun EpisodeEditorDialog(
    seriesId: Long,
    seasonId: Long,
    existing: EpisodeEntity?,
    defaultNumber: Int,
    streamCheckResult: StreamCheckResult?,
    onImportMedia: (Uri, String, (MediaFileEntity) -> Unit) -> Unit,
    onTestStreamUrl: (String, String) -> Unit,
    onSave: (EpisodeEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var epNum by remember { mutableStateOf((existing?.episodeNumber ?: defaultNumber).toString()) }
    var title by remember { mutableStateOf(existing?.title ?: "الحلقة $defaultNumber") }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var quality by remember { mutableStateOf(existing?.qualityLabel ?: "1080p") }
    var durationMin by remember { mutableStateOf(((existing?.durationSec ?: 0L) / 60).toString()) }
    var inputMode by remember {
        mutableStateOf(
            when {
                existing?.sourceType == "YOUTUBE" -> "YOUTUBE"
                !existing?.videoUrl.isNullOrBlank() -> "URL"
                else -> "LOCAL"
            }
        )
    }
    var videoPath by remember { mutableStateOf(existing?.videoPath ?: "") }
    var videoUrl by remember { mutableStateOf(existing?.videoUrl ?: "") }
    var sizeBytes by remember { mutableStateOf(existing?.fileSizeBytes ?: 0L) }
    var thumbPath by remember { mutableStateOf(existing?.thumbnailPath ?: "") }
    var subPath by remember { mutableStateOf(existing?.subtitlePath ?: "") }
    var accessType by remember { mutableStateOf(existing?.accessType ?: "FREE") }
    var downloadEnabled by remember { mutableStateOf(existing?.downloadEnabled ?: true) }
    var downloadAccessType by remember { mutableStateOf(existing?.downloadAccessType ?: "INHERIT") }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onImportMedia(it, "videos") { m -> videoPath = m.relativePath; sizeBytes = m.sizeBytes } }
    }
    val thumbPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onImportMedia(it, "posters") { m -> thumbPath = m.relativePath } }
    }
    val subPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onImportMedia(it, "subtitles") { m -> subPath = m.relativePath } }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = IceCardSurface,
        titleContentColor = InkDark,
        textContentColor = InkDark,
        title = { Text(if (existing == null) "إضافة حلقة جديدة" else "تعديل الحلقة", fontWeight = FontWeight.Black) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = epNum, onValueChange = { epNum = it }, label = { Text("الرقم") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = quality, onValueChange = { quality = it }, label = { Text("الجودة") }, colors = abotalalLightFieldColors(), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("اسم الحلقة") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("الوصف") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = durationMin, onValueChange = { durationMin = it }, label = { Text("المدة (دقائق)") }, colors = abotalalLightFieldColors(), modifier = Modifier.fillMaxWidth())

                Text("مصدر فيديو الحلقة (جميع الصيغ مدعومة):", style = MaterialTheme.typography.labelMedium, color = InkDark, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = inputMode == "LOCAL", onClick = { inputMode = "LOCAL" }, label = { Text("رفع ملف") })
                    FilterChip(selected = inputMode == "URL", onClick = { inputMode = "URL" }, label = { Text("رابط مباشر") })
                    FilterChip(selected = inputMode == "YOUTUBE", onClick = { inputMode = "YOUTUBE" }, label = { Text("يوتيوب") })
                }

                if (inputMode == "LOCAL") {
                    OutlinedButton(onClick = { videoPicker.launch(arrayOf("video/*", "*/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (videoPath.isBlank()) "اختيار ملف فيديو (MP4/MKV/WEBM/AVI/TS)" else "✓ الفيديو: ${videoPath.substringAfterLast('/')}")
                    }
                } else {
                    OutlinedTextField(
                        value = videoUrl,
                        onValueChange = { videoUrl = it },
                        label = { Text(if (inputMode == "YOUTUBE") "رابط فيديو يوتيوب *" else "رابط الفيديو (.mp4 / .mkv / .m3u8 / .mpd / rtsp) *") },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = { onTestStreamUrl(videoUrl, inputMode) }, modifier = Modifier.fillMaxWidth()) {
                        Text("فحص صلاحية الرابط")
                    }
                    if (streamCheckResult != null) {
                        Text(
                            text = streamCheckResult.message,
                            color = if (streamCheckResult.isReachable) EmeraldSuccess else if (streamCheckResult.isFormatCompatible) RoyalBlue else CinemaRed,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                OutlinedButton(onClick = { thumbPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (thumbPath.isBlank()) "صورة مصغرة للحلقة" else "✓ تم اختيار الصورة")
                }
                OutlinedButton(onClick = { subPicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (subPath.isBlank()) "ملف ترجمة (.vtt / .srt)" else "✓ الترجمة جاهزة")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = accessType == "FREE", onClick = { accessType = "FREE" }, label = { Text("مجانية") })
                    FilterChip(selected = accessType == "PAID", onClick = { accessType = "PAID" }, label = { Text("مدفوعة") })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("إظهار زر التحميل", style = MaterialTheme.typography.labelMedium, color = InkDark, fontWeight = FontWeight.Bold)
                    Switch(checked = downloadEnabled, onCheckedChange = { downloadEnabled = it })
                }
                if (downloadEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("INHERIT" to "عام", "FREE" to "مجاني", "PAID" to "مدفوع", "DISABLED" to "إيقاف").forEach { (k, l) ->
                            FilterChip(selected = downloadAccessType == k, onClick = { downloadAccessType = k }, label = { Text(l) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val resolvedUrl = if (inputMode == "LOCAL") "" else videoUrl.trim()
                val detectedType = if (inputMode == "LOCAL") "LOCAL" else StreamValidator.detectSourceType(resolvedUrl, inputMode)
                onSave(
                    EpisodeEntity(
                        id = existing?.id ?: 0L,
                        seriesId = seriesId,
                        seasonId = seasonId,
                        episodeNumber = epNum.toIntOrNull() ?: defaultNumber,
                        title = title.trim(),
                        description = desc.trim(),
                        thumbnailPath = thumbPath,
                        videoPath = if (inputMode == "LOCAL") videoPath else "",
                        subtitlePath = subPath,
                        durationSec = (durationMin.toLongOrNull() ?: 0L) * 60L,
                        fileSizeBytes = if (inputMode == "LOCAL") sizeBytes else 0L,
                        qualityLabel = quality.trim(),
                        accessType = accessType,
                        viewCount = existing?.viewCount ?: 0L,
                        sourceType = detectedType,
                        videoUrl = resolvedUrl,
                        youtubeVideoId = existing?.youtubeVideoId?.ifBlank {
                            com.example.media.YouTubePlaylistFetcher.extractVideoId(resolvedUrl).orEmpty()
                        } ?: com.example.media.YouTubePlaylistFetcher.extractVideoId(resolvedUrl).orEmpty(),
                        downloadEnabled = downloadEnabled,
                        downloadAccessType = downloadAccessType
                    )
                )
            }) { Text("حفظ الحلقة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
