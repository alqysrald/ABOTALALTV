package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.*
import com.example.data.model.LoungeIconConfig
import com.example.data.model.ServerRuntimeStatus
import com.example.data.repository.AbotalalRepository
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.util.formatBytes
import java.io.File

@Composable
fun ContentHubScreen(
    categories: List<CategoryEntity>,
    series: List<SeriesEntity>,
    recentEpisodes: List<EpisodeEntity>,
    movies: List<MovieEntity>,
    programs: List<ProgramEntity>,
    liveChannels: List<LiveChannelEntity>,
    audioFiles: List<AudioFileEntity>,
    books: List<BookEntity>,
    apps: List<AndroidAppEntity>,
    activeViewersCount: Int,
    serverStatus: ServerRuntimeStatus,
    iconConfig: LoungeIconConfig = LoungeIconConfig(),
    resolveLocalFile: (String) -> File?,
    onImportMedia: (Uri, String, (MediaFileEntity) -> Unit) -> Unit = { _, _, _ -> },
    onOpenCategory: (CategoryEntity) -> Unit,
    onOpenSeriesDetail: (Long) -> Unit,
    onOpenNewEpisodes: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddCategory: (String, String, String, String, String, String, String, Int, Int, Int, String, String) -> Unit,
    onUpdateCategory: (CategoryEntity) -> Unit,
    onMoveCategory: (CategoryEntity, Int) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }

    val sortedCategories = remember(categories) { categories.sortedBy { it.sortOrder } }
    val ramadanCat = sortedCategories.firstOrNull { it.slug == "ramadan_series" }
    val newEpsCat = sortedCategories.firstOrNull { it.slug == "new_episodes" }
    val culturalCat = sortedCategories.firstOrNull { it.slug == "cultural_library" }
    val gridCategories = remember(sortedCategories) {
        sortedCategories.filter { it.slug !in setOf("ramadan_series", "new_episodes", "cultural_library") }
    }
    val latestSeries = remember(series) { series.maxByOrNull { it.createdAt } }

    fun countForCategory(cat: CategoryEntity): Int = when (cat.sectionType) {
        "SERIES" -> series.count { it.categoryId == cat.id }
        "EPISODES" -> recentEpisodes.size
        "MOVIES" -> movies.count { it.categoryId == cat.id }
        "PROGRAMS" -> programs.count { it.categoryId == cat.id }
        "LIVE" -> liveChannels.count { it.categoryId == cat.id }
        "AUDIO" -> audioFiles.count { it.categoryId == cat.id }
        "BOOKS" -> books.count { it.categoryId == cat.id }
        "APPS" -> apps.count { it.categoryId == cat.id }
        else -> 0
    }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            AbotalalWaveHeader(
                title = null,
                subtitle = "استراحة عملاقة .. عالم من الترفيه",
                isServerLive = serverStatus.isRunning,
                onSearch = onOpenSearch,
                onSettings = onOpenSettings,
                actions = {
                    Surface(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(999.dp),
                        color = CinemaRed,
                        modifier = Modifier.testTag("add_category_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "إضافة قسم", tint = CrispWhite, modifier = Modifier.size(16.dp))
                            Text("قسم", style = MaterialTheme.typography.labelSmall, color = CrispWhite, fontWeight = FontWeight.Black)
                        }
                    }
                }
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Ramadan Series Hero Card (Matches Screenshot 3 Top Hero)
                item {
                    Surface(
                        onClick = {
                            if (ramadanCat != null) onOpenCategory(ramadanCat)
                            else sortedCategories.firstOrNull()?.let(onOpenCategory)
                        },
                        shape = RoundedCornerShape(22.dp),
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.5.dp, RoyalGold.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(174.dp)
                            .testTag("ramadan_hero_card")
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Image(
                                painter = painterResource(id = R.drawable.img_ramadan_decor),
                                contentDescription = "مسلسلات رمضان",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                DeepNavyVoid.copy(alpha = 0.90f),
                                                RoyalBlueDeep.copy(alpha = 0.55f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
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
                                            text = "أقوى المسلسلات الرمضانية",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrispWhite,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    if (ramadanCat != null) {
                                        IconButton(
                                            onClick = { editingCategory = ramadanCat },
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(DeepNavyVoid.copy(alpha = 0.6f))
                                        ) {
                                            Icon(Icons.Default.Tune, contentDescription = "تخصيص العرض", tint = CrispWhite, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }

                                Column {
                                    Text(
                                        text = ramadanCat?.title ?: "مسلسلات رمضان",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = RoyalGoldBright,
                                        fontWeight = FontWeight.Black
                                    )
                                    Text(
                                        text = "${ramadanCat?.let { countForCategory(it) } ?: 0} مسلسل رمضاني جاهز للمشاهدة",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CrispWhite
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    repeat(5) { idx ->
                                        Box(
                                            modifier = Modifier
                                                .size(if (idx == 0) 10.dp else 7.dp)
                                                .clip(CircleShape)
                                                .background(if (idx == 0) CinemaRed else CrispWhite.copy(alpha = 0.8f))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. New Section directly under Ramadan Series: "الحلقات الجديدة المضافة"
                item {
                    Surface(
                        onClick = onOpenNewEpisodes,
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, CinemaRed.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_episodes_banner_card")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(CinemaRedDeep, CinemaRed, RoyalBlue)
                                    )
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(CrispWhite.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.FiberNew, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(30.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = newEpsCat?.title ?: "الحلقات الجديدة المضافة",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = CrispWhite,
                                            fontWeight = FontWeight.Black
                                        )
                                        StatusPillBadge("${recentEpisodes.size} حلقة", DeepNavyVoid.copy(alpha = 0.7f), RoyalGoldBright)
                                    }
                                    val latestEp = recentEpisodes.firstOrNull()
                                    val latestParent = latestEp?.let { ep -> series.firstOrNull { it.id == ep.seriesId } }
                                    Text(
                                        text = if (latestEp != null)
                                            "آخر إضافة: ${latestParent?.title ?: ""} — الحلقة ${latestEp.episodeNumber} (${latestEp.title})"
                                        else
                                            "قسم تلقائي يعرض أحدث الحلقات المضافة للمشاهدين أسفل مسلسلات رمضان",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CrispWhite.copy(alpha = 0.92f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CrispWhite)
                            }
                        }
                    }
                }

                // 3. Latest Added Series Spotlight ("آخر مسلسل تم إضافته")
                if (latestSeries != null) {
                    item {
                        LightCleanCard(
                            onClick = { onOpenSeriesDetail(latestSeries.id) },
                            borderColor = RoyalBlueBright.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ContentPosterImage(
                                    relativePath = latestSeries.posterPath,
                                    contentDescription = latestSeries.title,
                                    resolveLocalFile = resolveLocalFile,
                                    modifier = Modifier.size(width = 64.dp, height = 84.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusPillBadge("آخر مسلسل تم إضافته", RoyalBlue)
                                        StatusPillBadge(latestSeries.translationType, RoyalGoldMuted)
                                        if (latestSeries.isNew) StatusPillBadge("جديد", CinemaRed)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = latestSeries.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = InkDark,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${latestSeries.subCategory} • ${latestSeries.releaseYear} • ${latestSeries.seasonsCount} مواسم",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = RoyalBlue)
                            }
                        }
                    }
                }

                // 4. 2-Column Rich Category Cards Grid matching Screenshot 3
                items(gridCategories.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { cat ->
                            RichRoyalCategoryCard(
                                category = cat,
                                itemCount = countForCategory(cat),
                                iconConfig = iconConfig,
                                resolveLocalFile = resolveLocalFile,
                                onClick = { onOpenCategory(cat) },
                                onCustomize = { editingCategory = cat },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // 5. Full-width Cultural Library Banner matching Screenshot 3
                if (culturalCat != null) {
                    item {
                        RichWideCulturalCard(
                            category = culturalCat,
                            itemCount = countForCategory(culturalCat),
                            resolveLocalFile = resolveLocalFile,
                            onClick = { onOpenCategory(culturalCat) },
                            onCustomize = { editingCategory = culturalCat }
                        )
                    }
                }

                // 6. Live Telemetry Bar matching Screenshot 3 bottom bar
                item {
                    LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TelemetryMiniStat(
                                icon = Icons.Default.People,
                                label = "المستخدمون الآن",
                                value = "$activeViewersCount •",
                                valueColor = EmeraldSuccess,
                                modifier = Modifier.weight(1f)
                            )
                            VerticalDivider(modifier = Modifier.height(34.dp), color = IceBorder)
                            TelemetryMiniStat(
                                icon = Icons.Default.Speed,
                                label = "جودة البث",
                                value = "عالية",
                                valueColor = EmeraldSuccess,
                                modifier = Modifier.weight(1f)
                            )
                            VerticalDivider(modifier = Modifier.height(34.dp), color = IceBorder)
                            TelemetryMiniStat(
                                icon = Icons.Default.Dns,
                                label = "حالة الخدمة",
                                value = if (serverStatus.isRunning) "ممتازة ✓" else "متوقفة",
                                valueColor = if (serverStatus.isRunning) EmeraldSuccess else CinemaRed,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("PROGRAMS") }
        var displayStyle by remember { mutableStateOf("GRID") }
        var accessType by remember { mutableStateOf("FREE") }
        var iconKey by remember { mutableStateOf("star") }
        var customIconPath by remember { mutableStateOf("") }
        var iconSizeDp by remember { mutableIntStateOf(iconConfig.sizePx.coerceIn(32, 72)) }
        var iconRadiusDp by remember { mutableIntStateOf(iconConfig.cornerRadiusPx.coerceIn(4, 36)) }
        var iconBorderWidthDp by remember { mutableIntStateOf(iconConfig.borderWidthPx.coerceIn(0, 4)) }
        var iconBorderHex by remember { mutableStateOf(iconConfig.borderColorHex) }
        var iconBgHex by remember { mutableStateOf(iconConfig.bgColorHex) }

        val svgOrImgPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { onImportMedia(it, "posters") { m -> customIconPath = m.relativePath } }
        }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = IceCardSurface,
            titleContentColor = InkDark,
            textContentColor = InkDark,
            title = { Text("إنشاء قسم أو تصنيف متكامل", fontWeight = FontWeight.Black) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("اسم القسم *") },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("وصف مختصر") },
                        colors = abotalalLightFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("نوع المحتوى:", style = MaterialTheme.typography.labelMedium, color = InkDark, fontWeight = FontWeight.Bold)
                    val types = listOf("SERIES" to "مسلسلات", "MOVIES" to "أفلام", "PROGRAMS" to "برامج/منوعات", "LIVE" to "بث مباشر", "AUDIO" to "صوتيات", "BOOKS" to "كتب", "APPS" to "تطبيقات")
                    types.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { (k, label) ->
                                FilterChip(selected = type == k, onClick = { type = k }, label = { Text(label) })
                            }
                        }
                    }
                    Text("طريقة العرض والوصول:", style = MaterialTheme.typography.labelMedium, color = InkDark, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("GRID" to "شبكة", "CAROUSEL" to "شريط", "WIDE" to "عريضة", "LIST" to "قائمة").forEach { (k, l) ->
                            FilterChip(selected = displayStyle == k, onClick = { displayStyle = k }, label = { Text(l) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = accessType == "FREE", onClick = { accessType = "FREE" }, label = { Text("مجاني") })
                        FilterChip(selected = accessType == "PAID", onClick = { accessType = "PAID" }, label = { Text("مدفوع") })
                    }
                    Text("تخصيص الأيقونة (SVG / PNG / رمز):", style = MaterialTheme.typography.labelMedium, color = InkDark, fontWeight = FontWeight.Bold)
                    OutlinedButton(
                        onClick = { svgOrImgPicker.launch(arrayOf("image/svg+xml", "image/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (customIconPath.isBlank()) "اختيار أيقونة SVG أو صورة مخصصة" else "✓ أيقونة: ${customIconPath.substringAfterLast('/')}")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("star" to "نجمة", "tv" to "تلفاز", "movie" to "فيلم", "crescent" to "هلال", "sports" to "مصارعة", "comedy" to "كوميديا").chunked(3).forEach { r ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                r.forEach { (k, lbl) ->
                                    FilterChip(selected = customIconPath.isBlank() && iconKey == k, onClick = { customIconPath = ""; iconKey = k }, label = { Text(lbl) })
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(36 to "صغير", 44 to "متوسط", 56 to "كبير").forEach { (sz, lbl) ->
                            FilterChip(selected = iconSizeDp == sz, onClick = { iconSizeDp = sz }, label = { Text(lbl) })
                        }
                        listOf(8 to "زوايا خفيفة", 14 to "عصري", 99 to "دائري").forEach { (r, lbl) ->
                            FilterChip(selected = iconRadiusDp == r, onClick = { iconRadiusDp = r }, label = { Text(lbl) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = iconBgHex,
                            onValueChange = { iconBgHex = it },
                            label = { Text("لون الخلفية") },
                            colors = abotalalLightFieldColors(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = iconBorderHex,
                            onValueChange = { iconBorderHex = it },
                            label = { Text("لون الإطار") },
                            colors = abotalalLightFieldColors(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddCategory(
                            title,
                            type,
                            desc,
                            accessType,
                            displayStyle,
                            iconKey,
                            customIconPath,
                            iconSizeDp,
                            iconRadiusDp,
                            iconBorderWidthDp,
                            iconBorderHex,
                            iconBgHex
                        )
                        showAddDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("حفظ القسم") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("إلغاء", color = CinemaRed) }
            }
        )
    }

    editingCategory?.let { cat ->
        var editTitle by remember(cat) { mutableStateOf(cat.title) }
        var editDesc by remember(cat) { mutableStateOf(cat.description) }
        var displayStyle by remember(cat) { mutableStateOf(cat.displayStyle) }
        var accessType by remember(cat) { mutableStateOf(cat.accessType) }
        var visible by remember(cat) { mutableStateOf(cat.isVisible && cat.isEnabled) }
        var customIconPath by remember(cat) { mutableStateOf(cat.customIconPath) }
        var iconSizeDp by remember(cat) { mutableIntStateOf(cat.iconSizeDp.coerceIn(32, 72)) }
        var iconRadiusDp by remember(cat) { mutableIntStateOf(cat.iconRadiusDp.coerceIn(4, 99)) }
        var iconBorderWidthDp by remember(cat) { mutableIntStateOf(cat.iconBorderWidthDp.coerceIn(0, 4)) }
        var iconBorderHex by remember(cat) { mutableStateOf(cat.iconBorderColorHex) }
        var iconBgHex by remember(cat) { mutableStateOf(cat.iconBgColorHex) }

        val editIconPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { onImportMedia(it, "posters") { m -> customIconPath = m.relativePath } }
        }

        AlertDialog(
            onDismissRequest = { editingCategory = null },
            containerColor = IceCardSurface,
            titleContentColor = InkDark,
            textContentColor = InkDark,
            title = { Text("تخصيص عرض قسم: ${cat.title}", fontWeight = FontWeight.Black) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("عنوان القسم") },
                        colors = abotalalLightFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editDesc,
                        onValueChange = { editDesc = it },
                        label = { Text("الوصف") },
                        colors = abotalalLightFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("شكل العرض في الواجهة:", style = MaterialTheme.typography.labelMedium, color = InkDark, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("GRID" to "شبكة", "CAROUSEL" to "شريط", "WIDE" to "عريضة", "LIST" to "قائمة").forEach { (k, l) ->
                            FilterChip(selected = displayStyle == k, onClick = { displayStyle = k }, label = { Text(l) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = accessType == "FREE", onClick = { accessType = "FREE" }, label = { Text("مجاني") })
                        FilterChip(selected = accessType == "PAID", onClick = { accessType = "PAID" }, label = { Text("مدفوع") })
                    }
                    OutlinedButton(
                        onClick = { editIconPicker.launch(arrayOf("image/svg+xml", "image/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (customIconPath.isBlank()) "رفع أيقونة SVG / PNG مخصصة" else "✓ أيقونة مخصصة (${customIconPath.substringAfterLast('/')})")
                    }
                    if (customIconPath.isNotBlank()) {
                        TextButton(onClick = { customIconPath = "" }) {
                            Text("استعادة الأيقونة الافتراضية", color = CinemaRed)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(36 to "36dp", 44 to "44dp", 56 to "56dp").forEach { (sz, lbl) ->
                            FilterChip(selected = iconSizeDp == sz, onClick = { iconSizeDp = sz }, label = { Text(lbl) })
                        }
                        listOf(8 to "مربع", 14 to "مستدير", 99 to "دائري").forEach { (r, lbl) ->
                            FilterChip(selected = iconRadiusDp == r, onClick = { iconRadiusDp = r }, label = { Text(lbl) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = iconBgHex,
                            onValueChange = { iconBgHex = it },
                            label = { Text("لون الخلفية") },
                            colors = abotalalLightFieldColors(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = iconBorderHex,
                            onValueChange = { iconBorderHex = it },
                            label = { Text("لون الإطار") },
                            colors = abotalalLightFieldColors(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("إظهار وتفعيل القسم", color = InkDark)
                        Switch(checked = visible, onCheckedChange = { visible = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onMoveCategory(cat, -1) }, modifier = Modifier.weight(1f)) { Text("تقديم للأعلى ↑") }
                        OutlinedButton(onClick = { onMoveCategory(cat, 1) }, modifier = Modifier.weight(1f)) { Text("تأخير للأسفل ↓") }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateCategory(
                            cat.copy(
                                title = editTitle.trim().ifBlank { cat.title },
                                description = editDesc.trim(),
                                displayStyle = displayStyle,
                                accessType = accessType,
                                customIconPath = customIconPath,
                                iconSizeDp = iconSizeDp,
                                iconRadiusDp = iconRadiusDp,
                                iconBorderWidthDp = iconBorderWidthDp,
                                iconBorderColorHex = iconBorderHex.ifBlank { "#FFFFFF" },
                                iconBgColorHex = iconBgHex,
                                isVisible = visible,
                                isEnabled = visible
                            )
                        )
                        editingCategory = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("حفظ التعديلات") }
            },
            dismissButton = {
                TextButton(onClick = { editingCategory = null }) { Text("إلغاء", color = CinemaRed) }
            }
        )
    }
}

@Composable
private fun RichRoyalCategoryCard(
    category: CategoryEntity,
    itemCount: Int,
    iconConfig: LoungeIconConfig,
    resolveLocalFile: (String) -> File?,
    onClick: () -> Unit,
    onCustomize: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = category.isEnabled && category.isVisible
    val iconSize = (if (category.iconSizeDp > 0) category.iconSizeDp else iconConfig.sizePx).coerceIn(32, 64).dp
    val iconRadius = category.iconRadiusDp.coerceIn(4, 36).dp
    val iconBg = parseHexColorOrDefault(category.iconBgColorHex, CrispWhite.copy(alpha = 0.16f))
    val iconBorderColor = parseHexColorOrDefault(category.iconBorderColorHex, Color.Transparent)
    val iconBorderWidth = category.iconBorderWidthDp.coerceIn(0, 3).dp

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 5.dp,
        border = BorderStroke(1.dp, if (active) RoyalBlueBright.copy(alpha = 0.45f) else CinemaRed.copy(alpha = 0.6f)),
        modifier = modifier
            .height(92.dp)
            .testTag("category_card_${category.slug}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = if (active) listOf(RoyalBlueDeep, RoyalBlue, RoyalBlueBright)
                        else listOf(Color(0xFF334155), Color(0xFF475569))
                    )
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = Path().apply {
                    moveTo(0f, size.height)
                    lineTo(size.width * 0.48f, size.height)
                    quadraticTo(size.width * 0.22f, size.height * 0.85f, 0f, size.height * 0.52f)
                    close()
                }
                drawPath(p, color = CinemaRed.copy(alpha = 0.88f))
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .clip(RoundedCornerShape(iconRadius))
                        .background(iconBg)
                        .then(
                            if (iconBorderWidth > 0.dp && iconBorderColor != Color.Transparent)
                                Modifier.border(iconBorderWidth, iconBorderColor, RoundedCornerShape(iconRadius))
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (category.customIconPath.isNotBlank()) {
                        ContentPosterImage(
                            relativePath = category.customIconPath,
                            contentDescription = category.title,
                            resolveLocalFile = resolveLocalFile,
                            cornerRadius = iconRadius,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(iconSize - 6.dp)
                        )
                    } else {
                        Icon(
                            imageVector = categoryIcon(category.sectionType, category.iconKey),
                            contentDescription = category.title,
                            tint = CrispWhite,
                            modifier = Modifier.size((iconSize * 0.6f))
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = CrispWhite,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$itemCount عنصر • ${displayStyleLabel(category.displayStyle)}${if (category.accessType == "PAID") " • مدفوع" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onCustomize,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = "تخصيص", tint = RoyalGoldBright, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun RichWideCulturalCard(
    category: CategoryEntity,
    itemCount: Int,
    resolveLocalFile: (String) -> File?,
    onClick: () -> Unit,
    onCustomize: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .testTag("category_card_${category.slug}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(listOf(RoyalBlueDeep, DeepNavyCard, RoyalBlue)))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = Path().apply {
                    moveTo(0f, size.height)
                    lineTo(size.width * 0.28f, size.height)
                    quadraticTo(size.width * 0.12f, size.height * 0.8f, 0f, size.height * 0.35f)
                    close()
                }
                drawPath(p, color = CinemaRed)
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(RoyalGold.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (category.customIconPath.isNotBlank()) {
                        ContentPosterImage(
                            relativePath = category.customIconPath,
                            contentDescription = category.title,
                            resolveLocalFile = resolveLocalFile,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(44.dp)
                        )
                    } else {
                        Icon(Icons.Default.AutoStories, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(30.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(category.title, style = MaterialTheme.typography.titleMedium, color = CrispWhite, fontWeight = FontWeight.Black)
                    Text("معرفة .. ثقافة .. إبداع ($itemCount كتاب)", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                }
                IconButton(onClick = onCustomize) {
                    Icon(Icons.Default.Tune, contentDescription = "تخصيص", tint = RoyalGoldBright)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CrispWhite)
            }
        }
    }
}

@Composable
private fun TelemetryMiniStat(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = label, tint = RoyalBlue, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkMuted)
        Text(value, style = MaterialTheme.typography.titleSmall, color = valueColor, fontWeight = FontWeight.Black)
    }
}

@Composable
fun CategoryContentScreen(
    category: CategoryEntity,
    series: List<SeriesEntity>,
    recentEpisodes: List<EpisodeEntity>,
    movies: List<MovieEntity>,
    programs: List<ProgramEntity>,
    liveChannels: List<LiveChannelEntity>,
    audioFiles: List<AudioFileEntity>,
    books: List<BookEntity>,
    apps: List<AndroidAppEntity>,
    resolveLocalFile: (String) -> File?,
    onBack: () -> Unit,
    onAddNew: () -> Unit,
    onUpdateCategory: (CategoryEntity) -> Unit,
    onOpenSeriesDetail: (Long) -> Unit,
    onEditSeries: (Long) -> Unit,
    onManageSeries: (Long) -> Unit,
    onDeleteSeries: (SeriesEntity) -> Unit,
    onToggleSeries: (SeriesEntity) -> Unit,
    onEditMovie: (Long) -> Unit,
    onDeleteMovie: (MovieEntity) -> Unit,
    onToggleMovie: (MovieEntity) -> Unit,
    onEditProgram: (Long) -> Unit,
    onDeleteProgram: (ProgramEntity) -> Unit,
    onToggleProgram: (ProgramEntity) -> Unit,
    onEditLive: (Long) -> Unit,
    onDeleteLive: (LiveChannelEntity) -> Unit,
    onToggleLive: (LiveChannelEntity) -> Unit,
    onEditAudio: (Long) -> Unit,
    onDeleteAudio: (AudioFileEntity) -> Unit,
    onEditBook: (Long) -> Unit,
    onDeleteBook: (BookEntity) -> Unit,
    onEditApp: (Long) -> Unit,
    onDeleteApp: (AndroidAppEntity) -> Unit,
    onOpenNewEpisodesScreen: () -> Unit,
    onOpenLiveCenterScreen: () -> Unit,
    onOpenFolderImport: (Long, String) -> Unit = { _, _ -> },
    onOpenSubscriptions: () -> Unit = {},
    onPlayMedia: (String, String, Boolean, String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filterAccess by remember { mutableStateOf("ALL") } // ALL, FREE, PAID
    var selectedSeriesSubCat by remember { mutableStateOf("الكل") }
    var selectedMovieSubCat by remember { mutableStateOf("الكل") }
    var selectedTranslation by remember { mutableStateOf("الكل") }

    val seriesMap = remember(series) { series.associateBy { it.id } }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(
                title = category.title,
                subtitle = category.description,
                onBack = onBack,
                actions = {
                    if (category.sectionType != "EPISODES") {
                        IconButton(
                            onClick = { onOpenFolderImport(category.id, category.sectionType) },
                            modifier = Modifier.testTag("folder_import_in_category")
                        ) {
                            Icon(Icons.Default.FolderCopy, contentDescription = "استيراد من مجلد", tint = RoyalGoldBright)
                        }
                        Button(
                            onClick = onAddNew,
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("add_item_in_category")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = CrispWhite, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("إضافة", color = CrispWhite, fontWeight = FontWeight.Black)
                        }
                    }
                }
            )

            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("ابحث داخل ${category.title}...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = RoyalBlue) },
                    colors = abotalalLightFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (category.accessType == "PAID") {
                    OutlinedButton(
                        onClick = onOpenSubscriptions,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ConfirmationNumber, contentDescription = null, tint = RoyalBlue)
                        Spacer(Modifier.width(6.dp))
                        Text("إدارة أكواد الاشتراك والحسابات لهذا القسم المدفوع")
                    }
                }

                // Sub-categories bar for SERIES (Matches user request for 6 dedicated Arabic series sections)
                if (category.sectionType == "SERIES") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("الكل") + AbotalalRepository.SERIES_SUBCATEGORIES) { sub ->
                            FilterChip(
                                selected = selectedSeriesSubCat == sub,
                                onClick = { selectedSeriesSubCat = sub },
                                label = { Text(sub) }
                            )
                        }
                    }
                }

                // Sub-categories bar for MOVIES
                if (category.sectionType == "MOVIES") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("الكل") + AbotalalRepository.MOVIE_SUBCATEGORIES) { sub ->
                            FilterChip(
                                selected = selectedMovieSubCat == sub,
                                onClick = { selectedMovieSubCat = sub },
                                label = { Text(sub) }
                            )
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("ALL" to "الكل", "FREE" to "مجاني", "PAID" to "مدفوع")) { (k, label) ->
                        FilterChip(selected = filterAccess == k, onClick = { filterAccess = k }, label = { Text(label) })
                    }
                    if (category.sectionType == "SERIES" || category.sectionType == "MOVIES") {
                        items(listOf("الكل", "مترجم", "مدبلج", "أصلي")) { t ->
                            FilterChip(selected = selectedTranslation == t, onClick = { selectedTranslation = t }, label = { Text(t) })
                        }
                    }
                    item {
                        AssistChip(
                            onClick = {
                                val nextStyle = when (category.displayStyle) {
                                    "GRID" -> "CAROUSEL"
                                    "CAROUSEL" -> "WIDE"
                                    "WIDE" -> "LIST"
                                    else -> "GRID"
                                }
                                onUpdateCategory(category.copy(displayStyle = nextStyle))
                            },
                            label = { Text("العرض: ${displayStyleLabel(category.displayStyle)}") },
                            leadingIcon = { Icon(Icons.Default.ViewModule, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (category.sectionType) {
                    "EPISODES" -> {
                        item {
                            Button(
                                onClick = onOpenNewEpisodesScreen,
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                                modifier = Modifier.fillMaxWidth().height(46.dp)
                            ) {
                                Text("فتح شاشة التحكم المستقلة بالحلقات الجديدة")
                            }
                        }
                        if (recentEpisodes.isEmpty()) {
                            item { EmptySectionCard(Icons.Default.VideoLibrary, "لا توجد حلقات جديدة بعد", "أضف حلقات في أي مسلسل وستظهر هنا تلقائياً") }
                        }
                        items(recentEpisodes.filter { search.isBlank() || it.title.contains(search, true) }, key = { it.id }) { ep ->
                            val parent = seriesMap[ep.seriesId]
                            val src = ep.videoUrl.ifBlank { ep.videoPath }
                            val isLocal = ep.videoUrl.isBlank() && ep.videoPath.isNotBlank()
                            LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ContentPosterImage(ep.thumbnailPath.ifBlank { parent?.posterPath.orEmpty() }, ep.title, resolveLocalFile, Modifier.size(58.dp, 78.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusPillBadge("جديد", CinemaRed)
                                            StatusPillBadge(ep.sourceType, RoyalBlue)
                                        }
                                        Text("${parent?.title ?: "مسلسل"} — الحلقة ${ep.episodeNumber}", style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Black)
                                        Text("${ep.title} • ${ep.qualityLabel}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                                    }
                                    if (src.isNotBlank()) {
                                        IconButton(onClick = { onPlayMedia("${parent?.title.orEmpty()} - ح${ep.episodeNumber}", src, isLocal, ep.subtitlePath) }) {
                                            Icon(Icons.Default.PlayCircleFilled, contentDescription = "تشغيل", tint = EmeraldSuccess, modifier = Modifier.size(30.dp))
                                        }
                                    }
                                    IconButton(onClick = { onOpenSeriesDetail(ep.seriesId) }) {
                                        Icon(Icons.Default.OpenInNew, contentDescription = "فتح المسلسل", tint = RoyalBlue)
                                    }
                                }
                            }
                        }
                    }

                    "SERIES" -> {
                        val catSeries = series.filter {
                            it.categoryId == category.id &&
                                (search.isBlank() || it.title.contains(search, true) || it.genre.contains(search, true)) &&
                                (filterAccess == "ALL" || it.accessType == filterAccess) &&
                                (selectedTranslation == "الكل" || it.translationType == selectedTranslation) &&
                                (selectedSeriesSubCat == "الكل" || matchesSubCategory(it.subCategory, selectedSeriesSubCat))
                        }

                        val latestInCat = catSeries.maxByOrNull { it.createdAt }
                        if (latestInCat != null && selectedSeriesSubCat == "الكل" && search.isBlank()) {
                            item {
                                LightCleanCard(
                                    onClick = { onOpenSeriesDetail(latestInCat.id) },
                                    borderColor = CinemaRed.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        ContentPosterImage(latestInCat.posterPath, latestInCat.title, resolveLocalFile, Modifier.size(66.dp, 90.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                StatusPillBadge("آخر مسلسل مضاف", CinemaRed)
                                                StatusPillBadge(latestInCat.translationType, RoyalBlue)
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(latestInCat.title, style = MaterialTheme.typography.titleMedium, color = InkDark, fontWeight = FontWeight.Black)
                                            Text("${latestInCat.subCategory} • ${latestInCat.releaseYear} • ⭐ ${latestInCat.rating}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                                        }
                                    }
                                }
                            }
                        }

                        if (catSeries.isEmpty()) {
                            item { EmptySectionCard(Icons.Default.Tv, "لا توجد مسلسلات", "أضف أول مسلسل في هذا القسم", "إضافة مسلسل", onAddNew) }
                        } else if (selectedSeriesSubCat == "الكل" && search.isBlank()) {
                            // Group cleanly into the 6 professional sub-category sections
                            val grouped = AbotalalRepository.SERIES_SUBCATEGORIES.mapNotNull { sub ->
                                val groupItems = catSeries.filter { matchesSubCategory(it.subCategory, sub) }
                                if (groupItems.isEmpty()) null else sub to groupItems
                            }
                            val ungrouped = catSeries.filter { s ->
                                AbotalalRepository.SERIES_SUBCATEGORIES.none { sub -> matchesSubCategory(s.subCategory, sub) }
                            }
                            val sections = grouped + if (ungrouped.isNotEmpty()) listOf("مسلسلات متنوعة" to ungrouped) else emptyList()

                            sections.forEach { (subTitle, groupItems) ->
                                item(key = "header_$subTitle") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(subTitle, style = MaterialTheme.typography.titleMedium, color = RoyalBlueDeep, fontWeight = FontWeight.Black)
                                        StatusPillBadge("${groupItems.size}", RoyalBlue)
                                    }
                                }
                                items(groupItems, key = { it.id }) { s ->
                                    SeriesManagementItemCard(
                                        series = s,
                                        resolveLocalFile = resolveLocalFile,
                                        onOpenDetail = { onOpenSeriesDetail(s.id) },
                                        onManage = { onManageSeries(s.id) },
                                        onEdit = { onEditSeries(s.id) },
                                        onToggle = { onToggleSeries(s) },
                                        onDelete = { onDeleteSeries(s) }
                                    )
                                }
                            }
                        } else {
                            items(catSeries, key = { it.id }) { s ->
                                SeriesManagementItemCard(
                                    series = s,
                                    resolveLocalFile = resolveLocalFile,
                                    onOpenDetail = { onOpenSeriesDetail(s.id) },
                                    onManage = { onManageSeries(s.id) },
                                    onEdit = { onEditSeries(s.id) },
                                    onToggle = { onToggleSeries(s) },
                                    onDelete = { onDeleteSeries(s) }
                                )
                            }
                        }
                    }

                    "MOVIES" -> {
                        val list = movies.filter {
                            it.categoryId == category.id &&
                                (search.isBlank() || it.title.contains(search, true)) &&
                                (filterAccess == "ALL" || it.accessType == filterAccess) &&
                                (selectedTranslation == "الكل" || it.translationType == selectedTranslation) &&
                                (selectedMovieSubCat == "الكل" || matchesSubCategory(it.subCategory, selectedMovieSubCat))
                        }
                        if (list.isEmpty()) item { EmptySectionCard(Icons.Default.Movie, "لا توجد أفلام", "أضف أول فيلم في هذا القسم", "إضافة فيلم", onAddNew) }
                        items(list, key = { it.id }) { m ->
                            val src = m.videoUrl.ifBlank { m.videoPath }
                            val isLocal = m.videoUrl.isBlank() && m.videoPath.isNotBlank()
                            LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ContentPosterImage(m.posterPath, m.title, resolveLocalFile, Modifier.size(62.dp, 86.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                            StatusPillBadge(m.translationType, RoyalBlue)
                                            if (m.isNew) StatusPillBadge("جديد", CinemaRed)
                                            AccessTypeBadge(m.accessType)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(m.title, style = MaterialTheme.typography.titleMedium, color = InkDark, fontWeight = FontWeight.Black)
                                        Text("${m.subCategory} • ${m.releaseYear} • ${m.qualityLabel} • ${m.sourceType}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                                    }
                                    if (src.isNotBlank()) {
                                        IconButton(onClick = { onPlayMedia(m.title, src, isLocal, m.subtitlePath) }) {
                                            Icon(Icons.Default.PlayCircleFilled, contentDescription = "تشغيل", tint = EmeraldSuccess, modifier = Modifier.size(30.dp))
                                        }
                                    }
                                    IconButton(onClick = { onToggleMovie(m) }) {
                                        Icon(if (m.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, contentDescription = "إظهار", tint = RoyalGoldMuted)
                                    }
                                    IconButton(onClick = { onEditMovie(m.id) }) {
                                        Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = RoyalBlue)
                                    }
                                    IconButton(onClick = { onDeleteMovie(m) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف", tint = CinemaRed)
                                    }
                                }
                            }
                        }
                    }

                    "PROGRAMS" -> {
                        val list = programs.filter {
                            it.categoryId == category.id &&
                                (search.isBlank() || it.title.contains(search, true)) &&
                                (filterAccess == "ALL" || it.accessType == filterAccess)
                        }
                        if (list.isEmpty()) item { EmptySectionCard(Icons.Default.LiveTv, "القسم فارغ", "أضف محتوى لهذا القسم", "إضافة محتوى", onAddNew) }
                        items(list, key = { it.id }) { p ->
                            val src = p.videoUrl.ifBlank { p.videoPath }
                            val isLocal = p.videoUrl.isBlank() && p.videoPath.isNotBlank()
                            LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ContentPosterImage(p.posterPath, p.title, resolveLocalFile, Modifier.size(60.dp, 80.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (p.isNew) StatusPillBadge("جديد", CinemaRed)
                                            StatusPillBadge(p.sourceType, RoyalBlue)
                                            AccessTypeBadge(p.accessType)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(p.title, style = MaterialTheme.typography.titleMedium, color = InkDark, fontWeight = FontWeight.Black)
                                        Text("${p.releaseYear} • ${p.qualityLabel} • ${p.viewCount} مشاهدة", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                                    }
                                    if (src.isNotBlank()) {
                                        IconButton(onClick = { onPlayMedia(p.title, src, isLocal, "") }) {
                                            Icon(Icons.Default.PlayCircleFilled, contentDescription = "تشغيل", tint = EmeraldSuccess, modifier = Modifier.size(30.dp))
                                        }
                                    }
                                    IconButton(onClick = { onToggleProgram(p) }) {
                                        Icon(if (p.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, contentDescription = "تبديل الظهور", tint = RoyalGoldMuted)
                                    }
                                    IconButton(onClick = { onEditProgram(p.id) }) {
                                        Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = RoyalBlue)
                                    }
                                    IconButton(onClick = { onDeleteProgram(p) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف", tint = CinemaRed)
                                    }
                                }
                            }
                        }
                    }

                    "LIVE" -> {
                        item {
                            Button(
                                onClick = onOpenLiveCenterScreen,
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                                modifier = Modifier.fillMaxWidth().height(46.dp)
                            ) {
                                Text("فتح شاشة مركز البث المباشر المستقلة")
                            }
                        }
                        val list = liveChannels.filter {
                            it.categoryId == category.id &&
                                (search.isBlank() || it.name.contains(search, true)) &&
                                (filterAccess == "ALL" || it.accessType == filterAccess)
                        }
                        if (list.isEmpty()) item { EmptySectionCard(Icons.Default.Sensors, "لا توجد قنوات بث", "أضف قناة بث مباشر وتحقق من رابطها", "إضافة قناة", onAddNew) }
                        items(list, key = { it.id }) { ch ->
                            LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ContentPosterImage(ch.logoPath, ch.name, resolveLocalFile, Modifier.size(56.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusPillBadge(ch.sourceType, RoyalBlue)
                                            StatusPillBadge(ch.qualityLabel, RoyalGoldMuted)
                                            AccessTypeBadge(ch.accessType)
                                        }
                                        Text(ch.name, style = MaterialTheme.typography.titleMedium, color = InkDark, fontWeight = FontWeight.Black)
                                        Text("${ch.categoryGroup} • ${if (ch.isStreamingEnabled) "البث يعمل" else "متوقف"}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                                    }
                                    IconButton(onClick = { onPlayMedia(ch.name, ch.streamUrl, false, "") }) {
                                        Icon(Icons.Default.PlayCircleFilled, contentDescription = "تشغيل القناة", tint = EmeraldSuccess, modifier = Modifier.size(30.dp))
                                    }
                                    Switch(checked = ch.isStreamingEnabled, onCheckedChange = { onToggleLive(ch) })
                                    IconButton(onClick = { onEditLive(ch.id) }) {
                                        Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = RoyalBlue)
                                    }
                                    IconButton(onClick = { onDeleteLive(ch) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف", tint = CinemaRed)
                                    }
                                }
                            }
                        }
                    }

                    "AUDIO" -> {
                        val list = audioFiles.filter { it.categoryId == category.id && (search.isBlank() || it.title.contains(search, true)) }
                        if (list.isEmpty()) item { EmptySectionCard(Icons.Default.LibraryMusic, "لا توجد صوتيات", "أضف ملفات قرآن أو صوتيات", "إضافة ملف صوتي", onAddNew) }
                        items(list, key = { it.id }) { a ->
                            val src = a.audioUrl.ifBlank { a.audioPath }
                            val isLocal = a.audioUrl.isBlank() && a.audioPath.isNotBlank()
                            LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ContentPosterImage(a.coverPath, a.title, resolveLocalFile, Modifier.size(54.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(a.title, style = MaterialTheme.typography.titleMedium, color = InkDark, fontWeight = FontWeight.Black)
                                        Text("${a.artistOrReciter} • ${a.sourceType} • ${formatBytes(a.fileSizeBytes)}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                                    }
                                    if (src.isNotBlank()) {
                                        IconButton(onClick = { onPlayMedia(a.title, src, isLocal, "") }) {
                                            Icon(Icons.Default.PlayCircleFilled, contentDescription = "استماع", tint = EmeraldSuccess, modifier = Modifier.size(30.dp))
                                        }
                                    }
                                    IconButton(onClick = { onEditAudio(a.id) }) { Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = RoyalBlue) }
                                    IconButton(onClick = { onDeleteAudio(a) }) { Icon(Icons.Default.Delete, contentDescription = "حذف", tint = CinemaRed) }
                                }
                            }
                        }
                    }

                    "BOOKS" -> {
                        val list = books.filter { it.categoryId == category.id && (search.isBlank() || it.title.contains(search, true)) }
                        if (list.isEmpty()) item { EmptySectionCard(Icons.Default.MenuBook, "لا توجد كتب", "أضف كتباً بصيغة PDF", "إضافة كتاب", onAddNew) }
                        items(list, key = { it.id }) { b ->
                            LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ContentPosterImage(b.coverPath, b.title, resolveLocalFile, Modifier.size(54.dp, 74.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(b.title, style = MaterialTheme.typography.titleMedium, color = InkDark, fontWeight = FontWeight.Black)
                                        Text("${b.author} • ${b.fileFormat} • ${formatBytes(b.fileSizeBytes)}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                                    }
                                    IconButton(onClick = { onEditBook(b.id) }) { Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = RoyalBlue) }
                                    IconButton(onClick = { onDeleteBook(b) }) { Icon(Icons.Default.Delete, contentDescription = "حذف", tint = CinemaRed) }
                                }
                            }
                        }
                    }

                    "APPS" -> {
                        val list = apps.filter { it.categoryId == category.id && (search.isBlank() || it.name.contains(search, true)) }
                        if (list.isEmpty()) item { EmptySectionCard(Icons.Default.Android, "لا توجد تطبيقات", "أضف تطبيقات Android للتحميل المحلي", "إضافة تطبيق", onAddNew) }
                        items(list, key = { it.id }) { app ->
                            LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ContentPosterImage(app.iconPath, app.name, resolveLocalFile, Modifier.size(54.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(app.name, style = MaterialTheme.typography.titleMedium, color = InkDark, fontWeight = FontWeight.Black)
                                        Text("v${app.versionName} • ${formatBytes(app.fileSizeBytes)} • ${app.downloadCount} تحميل", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                                    }
                                    IconButton(onClick = { onEditApp(app.id) }) { Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = RoyalBlue) }
                                    IconButton(onClick = { onDeleteApp(app) }) { Icon(Icons.Default.Delete, contentDescription = "حذف", tint = CinemaRed) }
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
private fun SeriesManagementItemCard(
    series: SeriesEntity,
    resolveLocalFile: (String) -> File?,
    onOpenDetail: () -> Unit,
    onManage: () -> Unit,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    LightCleanCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpenDetail
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ContentPosterImage(
                relativePath = series.posterPath,
                contentDescription = series.title,
                resolveLocalFile = resolveLocalFile,
                modifier = Modifier.size(width = 64.dp, height = 90.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPillBadge(series.translationType, RoyalBlue)
                    if (series.isNew) StatusPillBadge("جديد", CinemaRed)
                    StatusPillBadge("${series.releaseYear}", RoyalGoldMuted)
                }
                Spacer(Modifier.height(4.dp))
                Text(series.title, style = MaterialTheme.typography.titleMedium, color = InkDark, fontWeight = FontWeight.Black)
                Text(
                    "${series.subCategory} • ${series.seasonsCount} مواسم • ★ ${series.rating}",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Row {
                    IconButton(onClick = onToggle, modifier = Modifier.size(36.dp)) {
                        Icon(if (series.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, contentDescription = "إظهار/إخفاء", tint = RoyalGoldMuted)
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = RoyalBlue)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف", tint = CinemaRed)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Surface(
                    onClick = onManage,
                    shape = RoundedCornerShape(999.dp),
                    color = RoyalBlue.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "المواسم والحلقات",
                        style = MaterialTheme.typography.labelSmall,
                        color = RoyalBlueDeep,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

private fun matchesSubCategory(stored: String, target: String): Boolean {
    if (stored.equals(target, ignoreCase = true)) return true
    if (stored.isBlank()) return false
    return target.endsWith(stored) || stored.endsWith(target)
}

private fun displayStyleLabel(key: String): String = when (key) {
    "CAROUSEL" -> "شريط"
    "WIDE" -> "عريضة"
    "LIST" -> "قائمة"
    else -> "شبكة"
}

private fun categoryIcon(sectionType: String, iconKey: String = ""): ImageVector = when {
    iconKey == "crescent" -> Icons.Default.NightsStay
    iconKey == "sparkles" -> Icons.Default.AutoAwesome
    iconKey == "sports" -> Icons.Default.SportsKabaddi
    iconKey == "comedy" -> Icons.Default.TheaterComedy
    iconKey == "quran" -> Icons.Default.MenuBook
    sectionType == "SERIES" -> Icons.Default.Tv
    sectionType == "MOVIES" -> Icons.Default.Movie
    sectionType == "LIVE" -> Icons.Default.Sensors
    sectionType == "AUDIO" -> Icons.Default.Headphones
    sectionType == "BOOKS" -> Icons.Default.MenuBook
    sectionType == "APPS" -> Icons.Default.Android
    else -> Icons.Default.Theaters
}
