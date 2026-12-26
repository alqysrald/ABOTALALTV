package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.*
import com.example.data.model.FallbackImagesConfig
import com.example.data.model.HeroSliderConfig
import com.example.data.model.LoungeIconConfig
import com.example.data.model.LoungeIdentityConfig
import com.example.data.model.OccasionThemeConfig
import com.example.ui.components.*
import com.example.ui.theme.*
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdentitySettingsScreen(
    identity: LoungeIdentityConfig,
    posters: List<PosterEntity>,
    categories: List<CategoryEntity>,
    heroSlides: List<HeroSlideEntity> = emptyList(),
    sliderConfig: HeroSliderConfig = HeroSliderConfig(),
    iconConfig: LoungeIconConfig = LoungeIconConfig(),
    series: List<SeriesEntity> = emptyList(),
    movies: List<MovieEntity> = emptyList(),
    programs: List<ProgramEntity> = emptyList(),
    liveChannels: List<LiveChannelEntity> = emptyList(),
    apps: List<AndroidAppEntity> = emptyList(),
    resolveLocalFile: (String) -> File? = { null },
    onImportMedia: (Uri, String, (MediaFileEntity) -> Unit) -> Unit,
    onSaveIdentity: (LoungeIdentityConfig) -> Unit,
    onAddPoster: (PosterEntity) -> Unit,
    onDeletePoster: (PosterEntity) -> Unit,
    onUpdateCategory: (CategoryEntity) -> Unit,
    onMoveCategory: (CategoryEntity, Int) -> Unit,
    onSaveHeroSliderConfig: (HeroSliderConfig) -> Unit = {},
    onSaveHeroSlide: (HeroSlideEntity) -> Unit = {},
    onDeleteHeroSlide: (HeroSlideEntity) -> Unit = {},
    onSaveIconConfig: (LoungeIconConfig) -> Unit = {},
    fallbackImages: FallbackImagesConfig = FallbackImagesConfig(),
    onSaveFallbackImages: (FallbackImagesConfig) -> Unit = {},
    onBack: () -> Unit
) {
    var cfg by remember { mutableStateOf(identity) }
    var isDirty by remember { mutableStateOf(false) }
    LaunchedEffect(identity) {
        if (!isDirty) cfg = identity
    }

    var sliderCfg by remember { mutableStateOf(sliderConfig) }
    var sliderDirty by remember { mutableStateOf(false) }
    LaunchedEffect(sliderConfig) {
        if (!sliderDirty) sliderCfg = sliderConfig
    }

    var icCfg by remember { mutableStateOf(iconConfig) }
    var icDirty by remember { mutableStateOf(false) }
    LaunchedEffect(iconConfig) {
        if (!icDirty) icCfg = iconConfig
    }

    var fbCfg by remember { mutableStateOf(fallbackImages) }
    var fbDirty by remember { mutableStateOf(false) }
    LaunchedEffect(fallbackImages) {
        if (!fbDirty) fbCfg = fallbackImages
    }
    var pendingFallbackSlot by remember { mutableStateOf<String?>(null) }

    var bannerTitle by remember { mutableStateOf("") }
    var showAddSlideDialog by remember { mutableStateOf(false) }
    var pendingIconCat by remember { mutableStateOf<CategoryEntity?>(null) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            onImportMedia(it, "posters") { m ->
                cfg = cfg.copy(logoPath = m.relativePath)
                isDirty = true
            }
        }
    }
    val heroPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            onImportMedia(it, "posters") { m ->
                cfg = cfg.copy(heroBannerPath = m.relativePath)
                isDirty = true
            }
        }
    }
    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            onImportMedia(it, "posters") { m ->
                cfg = cfg.copy(backgroundImagePath = m.relativePath)
                isDirty = true
            }
        }
    }
    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            onImportMedia(it, "posters") { m ->
                onAddPoster(PosterEntity(title = bannerTitle.ifBlank { "بنر ترويجي" }, imagePath = m.relativePath, targetType = "BANNER"))
                bannerTitle = ""
            }
        }
    }
    val categorySvgOrImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val targetCat = pendingIconCat
        if (uri != null && targetCat != null) {
            onImportMedia(uri, "posters") { m ->
                onUpdateCategory(targetCat.copy(customIconPath = m.relativePath))
                pendingIconCat = null
            }
        }
    }
    val fallbackImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val slot = pendingFallbackSlot
        if (uri != null && slot != null) {
            onImportMedia(uri, "posters") { m ->
                fbCfg = when (slot) {
                    "global" -> fbCfg.copy(globalFallbackPath = m.relativePath)
                    "series" -> fbCfg.copy(defaultSeriesPosterPath = m.relativePath)
                    "movie" -> fbCfg.copy(defaultMoviePosterPath = m.relativePath)
                    "episode" -> fbCfg.copy(defaultEpisodeThumbPath = m.relativePath)
                    "program" -> fbCfg.copy(defaultProgramPosterPath = m.relativePath)
                    "live" -> fbCfg.copy(defaultLiveLogoPath = m.relativePath)
                    "audio" -> fbCfg.copy(defaultAudioCoverPath = m.relativePath)
                    "book" -> fbCfg.copy(defaultBookCoverPath = m.relativePath)
                    "app" -> fbCfg.copy(defaultAppIconPath = m.relativePath)
                    else -> fbCfg
                }
                fbDirty = true
                pendingFallbackSlot = null
            }
        }
    }

    SectionGradientBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalScreenHeader(title = "إعدادات وهوية الاستراحة", subtitle = "تنعكس التغييرات فوراً على واجهة العملاء", onBack = onBack)

            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Texts & Images
                CinemaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("النصوص والشعار (يدعم PNG / WebP / SVG)", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = cfg.loungeName,
                        onValueChange = { cfg = cfg.copy(loungeName = it); isDirty = true },
                        label = { Text("اسم الاستراحة") },
                        colors = abotalalDarkFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("identity_lounge_name_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = cfg.subtitle,
                        onValueChange = { cfg = cfg.copy(subtitle = it); isDirty = true },
                        label = { Text("العنوان الفرعي") },
                        colors = abotalalDarkFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = cfg.welcomePhrase,
                        onValueChange = { cfg = cfg.copy(welcomePhrase = it); isDirty = true },
                        label = { Text("العبارة الترحيبية") },
                        colors = abotalalDarkFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = cfg.aboutText,
                        onValueChange = { cfg = cfg.copy(aboutText = it); isDirty = true },
                        label = { Text("النص التعريفي") },
                        colors = abotalalDarkFieldColors(),
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = cfg.contactInfo,
                        onValueChange = { cfg = cfg.copy(contactInfo = it); isDirty = true },
                        label = { Text("معلومات التواصل") },
                        colors = abotalalDarkFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { logoPicker.launch(arrayOf("image/svg+xml", "image/*")) }, modifier = Modifier.weight(1f)) {
                            Text(if (cfg.logoPath.isBlank()) "تغيير الشعار" else "✓ شعار مخصص", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(onClick = { heroPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                            Text(if (cfg.heroBannerPath.isBlank()) "الصورة الرئيسية" else "✓ رئيسية", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(onClick = { bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                            Text(if (cfg.backgroundImagePath.isBlank()) "صورة الخلفية" else "✓ خلفية", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (cfg.logoPath.isNotBlank() || cfg.backgroundImagePath.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (cfg.logoPath.isNotBlank()) {
                                TextButton(onClick = { cfg = cfg.copy(logoPath = ""); isDirty = true }) { Text("إعادة الشعار الافتراضي", color = CinemaRedSoft) }
                            }
                            if (cfg.backgroundImagePath.isNotBlank()) {
                                TextButton(onClick = { cfg = cfg.copy(backgroundImagePath = ""); isDirty = true }) { Text("مسح الخلفية", color = CinemaRedSoft) }
                            }
                        }
                    }
                }

                // 2. Colors, Card Style & Home Featured Mode
                CinemaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("الألوان وشكل البطاقات وأولوية الرئيسية", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cfg.primaryColorHex,
                            onValueChange = { cfg = cfg.copy(primaryColorHex = it); isDirty = true },
                            label = { Text("اللون الأساسي") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cfg.secondaryColorHex,
                            onValueChange = { cfg = cfg.copy(secondaryColorHex = it); isDirty = true },
                            label = { Text("الذهبي/الثانوي") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cfg.accentRedHex,
                            onValueChange = { cfg = cfg.copy(accentRedHex = it); isDirty = true },
                            label = { Text("الأحمر التفاعلي") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cfg.backgroundColorHex,
                            onValueChange = { cfg = cfg.copy(backgroundColorHex = it); isDirty = true },
                            label = { Text("خلفية المتصفح") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("شكل البطاقات", style = MaterialTheme.typography.labelMedium, color = SoftSilver)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("CINEMA" to "سينمائي", "COMPACT" to "مضغوط", "POSTER_WIDE" to "عريض").forEach { (k, label) ->
                            FilterChip(selected = cfg.cardStyle == k, onClick = { cfg = cfg.copy(cardStyle = k); isDirty = true }, label = { Text(label) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("ترتيب ظهور أقسام الصفحة الرئيسية", style = MaterialTheme.typography.labelMedium, color = SoftSilver)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "ALL_RECENT" to "الأحدث تلقائياً",
                            "SERIES_FIRST" to "المسلسلات أولاً",
                            "MOVIES_FIRST" to "الأفلام أولاً",
                            "LIVE_FIRST" to "البث المباشر أولاً"
                        ).forEach { (k, label) ->
                            FilterChip(selected = cfg.homeFeaturedMode == k, onClick = { cfg = cfg.copy(homeFeaturedMode = k); isDirty = true }, label = { Text(label) })
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onSaveIdentity(cfg)
                            isDirty = false
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_identity_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                    ) { Text("حفظ الهوية وتحديث المتصفح فوراً", fontWeight = FontWeight.Black) }
                }

                // 3. Full Main Hero Slider Controller (Phase 3)
                CinemaCard(modifier = Modifier.fillMaxWidth(), borderColor = RoyalBlueBright.copy(alpha = 0.7f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("التحكم الكامل بالسلايدر الرئيسي", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                            Text("يعرض الجديد تلقائياً أو شرائح وإعلانات مخصصة", style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                        }
                        Button(
                            onClick = { showAddSlideDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("add_hero_slide_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("شريحة / إعلان")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "HYBRID" to "تلقائي + مخصص",
                            "AUTO_NEW" to "المحتوى الجديد تلقائياً",
                            "MANUAL" to "يدوي فقط"
                        ).forEach { (m, label) ->
                            FilterChip(
                                selected = sliderCfg.mode == m,
                                onClick = { sliderCfg = sliderCfg.copy(mode = m); sliderDirty = true },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sliderCfg.autoSlideSec.toString(),
                            onValueChange = { sliderCfg = sliderCfg.copy(autoSlideSec = (it.toIntOrNull() ?: 5).coerceIn(2, 30)); sliderDirty = true },
                            label = { Text("مدة التبديل (ثانية)") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sliderCfg.maxAutoSlides.toString(),
                            onValueChange = { sliderCfg = sliderCfg.copy(maxAutoSlides = (it.toIntOrNull() ?: 5).coerceIn(1, 12)); sliderDirty = true },
                            label = { Text("عدد شرائح التلقائي") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onSaveHeroSliderConfig(sliderCfg)
                            sliderDirty = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("حفظ إعدادات السلايدر") }

                    if (heroSlides.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = SubtleBorder)
                        Spacer(Modifier.height(8.dp))
                        Text("الشرائح والإعلانات المضافة (${heroSlides.size})", style = MaterialTheme.typography.labelLarge, color = CrispWhite)
                        Spacer(Modifier.height(6.dp))
                        heroSlides.sortedBy { it.sortOrder }.forEach { slide ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ContentPosterImage(
                                    relativePath = slide.imagePath,
                                    contentDescription = slide.title,
                                    resolveLocalFile = resolveLocalFile,
                                    modifier = Modifier.size(56.dp, 38.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(slide.title, color = CrispWhite, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if (slide.slideType == "AD") "إعلان • ${slide.buttonText}" else "${slide.contentType} • ${slide.buttonText}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RoyalGold
                                    )
                                }
                                Switch(
                                    checked = slide.isActive,
                                    onCheckedChange = { onSaveHeroSlide(slide.copy(isActive = it)) }
                                )
                                IconButton(onClick = { onDeleteHeroSlide(slide) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف الشريحة", tint = CinemaRedSoft)
                                }
                            }
                        }
                    }
                }

                // 4. Global Icon Customization + Per-Category SVG / PNG Upload (Phase 3)
                CinemaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("تخصيص الأيقونات وملفات SVG", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = icCfg.sizePx.toString(),
                            onValueChange = { icCfg = icCfg.copy(sizePx = (it.toIntOrNull() ?: 46).coerceIn(28, 96)); icDirty = true },
                            label = { Text("الحجم (dp/px)") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = icCfg.cornerRadiusPx.toString(),
                            onValueChange = { icCfg = icCfg.copy(cornerRadiusPx = (it.toIntOrNull() ?: 14).coerceIn(0, 48)); icDirty = true },
                            label = { Text("انحناء الحواف") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = icCfg.borderWidthPx.toString(),
                            onValueChange = { icCfg = icCfg.copy(borderWidthPx = (it.toIntOrNull() ?: 1).coerceIn(0, 8)); icDirty = true },
                            label = { Text("سمك الإطار") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = icCfg.borderColorHex,
                            onValueChange = { icCfg = icCfg.copy(borderColorHex = it); icDirty = true },
                            label = { Text("لون الإطار") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = icCfg.bgColorHex,
                            onValueChange = { icCfg = icCfg.copy(bgColorHex = it); icDirty = true },
                            label = { Text("خلفية الأيقونة") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onSaveIconConfig(icCfg)
                            icDirty = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("حفظ تنسيق الأيقونات") }

                    Spacer(Modifier.height(10.dp))
                    Text("أيقونات الأقسام المخصصة (SVG أو صورة):", style = MaterialTheme.typography.labelLarge, color = SoftSilver)
                    Spacer(Modifier.height(6.dp))
                    categories.sortedBy { it.sortOrder }.forEach { cat ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            ContentPosterImage(
                                relativePath = cat.customIconPath,
                                contentDescription = cat.title,
                                resolveLocalFile = resolveLocalFile,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(cat.title, color = CrispWhite, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            TextButton(onClick = {
                                pendingIconCat = cat
                                categorySvgOrImagePicker.launch(arrayOf("image/svg+xml", "image/*"))
                            }) { Text(if (cat.customIconPath.isBlank()) "رفع SVG/صورة" else "تغيير") }
                            if (cat.customIconPath.isNotBlank()) {
                                IconButton(onClick = { onUpdateCategory(cat.copy(customIconPath = "")) }) {
                                    Icon(Icons.Default.Close, contentDescription = "إزالة الأيقونة", tint = CinemaRedSoft)
                                }
                            }
                        }
                    }
                }

                // 4b. Fallback / Placeholder Images Controller (الصور البديلة)
                CinemaCard(modifier = Modifier.fillMaxWidth(), borderColor = RoyalGold.copy(alpha = 0.55f)) {
                    Text("الصور البديلة الافتراضية للمحتوى", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                    Text(
                        "تظهر تلقائياً عند عدم وجود صورة غلاف أو بوستر في الاستراحة وتطبيق المشاهدين",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSilver
                    )
                    Spacer(Modifier.height(8.dp))
                    val slots = listOf(
                        Triple("global", "الصورة البديلة العامة", fbCfg.globalFallbackPath),
                        Triple("series", "بوستر المسلسلات الافتراضي", fbCfg.defaultSeriesPosterPath),
                        Triple("movie", "بوستر الأفلام الافتراضي", fbCfg.defaultMoviePosterPath),
                        Triple("episode", "صورة الحلقات الافتراضية", fbCfg.defaultEpisodeThumbPath),
                        Triple("program", "بوستر البرامج الافتراضي", fbCfg.defaultProgramPosterPath),
                        Triple("live", "شعار قنوات البث الافتراضي", fbCfg.defaultLiveLogoPath),
                        Triple("audio", "غلاف الصوتيات/القرآن الافتراضي", fbCfg.defaultAudioCoverPath),
                        Triple("book", "غلاف الكتب الافتراضي", fbCfg.defaultBookCoverPath),
                        Triple("app", "أيقونة التطبيقات الافتراضية", fbCfg.defaultAppIconPath)
                    )
                    slots.forEach { (slotKey, label, path) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            ContentPosterImage(
                                relativePath = path,
                                contentDescription = label,
                                resolveLocalFile = resolveLocalFile,
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(label, color = CrispWhite, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = {
                                pendingFallbackSlot = slotKey
                                fallbackImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }) { Text(if (path.isBlank()) "اختيار" else "تغيير") }
                            if (path.isNotBlank()) {
                                IconButton(onClick = {
                                    fbCfg = when (slotKey) {
                                        "global" -> fbCfg.copy(globalFallbackPath = "")
                                        "series" -> fbCfg.copy(defaultSeriesPosterPath = "")
                                        "movie" -> fbCfg.copy(defaultMoviePosterPath = "")
                                        "episode" -> fbCfg.copy(defaultEpisodeThumbPath = "")
                                        "program" -> fbCfg.copy(defaultProgramPosterPath = "")
                                        "live" -> fbCfg.copy(defaultLiveLogoPath = "")
                                        "audio" -> fbCfg.copy(defaultAudioCoverPath = "")
                                        "book" -> fbCfg.copy(defaultBookCoverPath = "")
                                        "app" -> fbCfg.copy(defaultAppIconPath = "")
                                        else -> fbCfg
                                    }
                                    fbDirty = true
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "مسح الصورة البديلة", tint = CinemaRedSoft)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onSaveFallbackImages(fbCfg)
                            fbDirty = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold),
                        modifier = Modifier.fillMaxWidth().testTag("save_fallback_images_btn")
                    ) { Text("حفظ الصور البديلة وتطبيقها فوراً", color = DeepNavyVoid, fontWeight = FontWeight.Black) }
                }

                // 5. Promo Banners
                CinemaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("البنرات الإعلانية (${posters.size})", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = bannerTitle,
                            onValueChange = { bannerTitle = it },
                            label = { Text("عنوان البنر") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("إضافة بنر") }
                    }
                    posters.forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(p.title, color = CrispWhite, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onDeletePoster(p) }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف البنر", tint = CinemaRedSoft)
                            }
                        }
                    }
                }

                // 6. Categories Order & Visibility
                CinemaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("ترتيب وإظهار الأقسام في المتصفح", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                    categories.sortedBy { it.sortOrder }.forEach { cat ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(cat.title, color = CrispWhite, modifier = Modifier.weight(1f))
                            TextButton(onClick = { onMoveCategory(cat, -1) }) { Text("↑") }
                            TextButton(onClick = { onMoveCategory(cat, 1) }) { Text("↓") }
                            Switch(checked = cat.isVisible, onCheckedChange = { onUpdateCategory(cat.copy(isVisible = it)) })
                        }
                    }
                }
            }
        }
    }

    if (showAddSlideDialog) {
        AddHeroSlideDialog(
            series = series,
            movies = movies,
            programs = programs,
            liveChannels = liveChannels,
            apps = apps,
            nextSortOrder = (heroSlides.maxOfOrNull { it.sortOrder } ?: 0) + 1,
            onImportMedia = onImportMedia,
            onDismiss = { showAddSlideDialog = false },
            onSave = { slide ->
                onSaveHeroSlide(slide)
                showAddSlideDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddHeroSlideDialog(
    series: List<SeriesEntity>,
    movies: List<MovieEntity>,
    programs: List<ProgramEntity>,
    liveChannels: List<LiveChannelEntity>,
    apps: List<AndroidAppEntity>,
    nextSortOrder: Int,
    onImportMedia: (Uri, String, (MediaFileEntity) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (HeroSlideEntity) -> Unit
) {
    var slideType by remember { mutableStateOf("CONTENT") } // CONTENT or AD
    var contentType by remember { mutableStateOf("SERIES") }
    var contentId by remember { mutableLongStateOf(0L) }
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var badgeText by remember { mutableStateOf("مميز") }
    var imagePath by remember { mutableStateOf("") }
    var buttonText by remember { mutableStateOf("مشاهدة الآن") }
    var actionUrl by remember { mutableStateOf("") }

    val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onImportMedia(it, "posters") { m -> imagePath = m.relativePath } }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepNavyElevated,
        titleContentColor = RoyalGold,
        textContentColor = CrispWhite,
        title = { Text("إضافة شريحة للسلايدر الرئيسي", fontWeight = FontWeight.Black) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = slideType == "CONTENT", onClick = { slideType = "CONTENT" }, label = { Text("محتوى محدد") })
                    FilterChip(selected = slideType == "AD", onClick = { slideType = "AD"; buttonText = "زيارة الرابط" }, label = { Text("إعلان مخصص") })
                }

                if (slideType == "CONTENT") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "SERIES" to "مسلسل",
                            "MOVIE" to "فيلم",
                            "LIVE" to "بث مباشر",
                            "PROGRAM" to "برنامج",
                            "APP" to "تطبيق"
                        ).forEach { (k, label) ->
                            FilterChip(selected = contentType == k, onClick = { contentType = k; contentId = 0L }, label = { Text(label) })
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        when (contentType) {
                            "SERIES" -> items(series.take(15)) { s ->
                                FilterChip(
                                    selected = contentId == s.id,
                                    onClick = {
                                        contentId = s.id
                                        title = s.title
                                        subtitle = "${s.subCategory} • ${s.releaseYear}"
                                        imagePath = s.coverPath.ifBlank { s.posterPath }
                                    },
                                    label = { Text(s.title) }
                                )
                            }
                            "MOVIE" -> items(movies.take(15)) { m ->
                                FilterChip(
                                    selected = contentId == m.id,
                                    onClick = {
                                        contentId = m.id
                                        title = m.title
                                        subtitle = "${m.subCategory} • ${m.releaseYear}"
                                        imagePath = m.coverPath.ifBlank { m.posterPath }
                                    },
                                    label = { Text(m.title) }
                                )
                            }
                            "LIVE" -> items(liveChannels.take(15)) { ch ->
                                FilterChip(
                                    selected = contentId == ch.id,
                                    onClick = {
                                        contentId = ch.id
                                        title = ch.name
                                        subtitle = ch.categoryGroup
                                        imagePath = ch.logoPath
                                    },
                                    label = { Text(ch.name) }
                                )
                            }
                            "PROGRAM" -> items(programs.take(15)) { p ->
                                FilterChip(
                                    selected = contentId == p.id,
                                    onClick = {
                                        contentId = p.id
                                        title = p.title
                                        subtitle = p.genre
                                        imagePath = p.posterPath
                                    },
                                    label = { Text(p.title) }
                                )
                            }
                            "APP" -> items(apps.take(15)) { app ->
                                FilterChip(
                                    selected = contentId == app.id,
                                    onClick = {
                                        contentId = app.id
                                        title = app.name
                                        subtitle = "${app.subCategory} • v${app.versionName}"
                                        imagePath = app.iconPath
                                        buttonText = "عرض التطبيق"
                                    },
                                    label = { Text(app.name) }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("العنوان الرئيسي") }, colors = abotalalDarkFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("الوصف المختصر") }, colors = abotalalDarkFieldColors(), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = badgeText, onValueChange = { badgeText = it }, label = { Text("الشارة") }, colors = abotalalDarkFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = buttonText, onValueChange = { buttonText = it }, label = { Text("نص الزر") }, colors = abotalalDarkFieldColors(), modifier = Modifier.weight(1f))
                }
                if (slideType == "AD") {
                    OutlinedTextField(value = actionUrl, onValueChange = { actionUrl = it }, label = { Text("رابط أو إجراء الإعلان (اختياري)") }, colors = abotalalDarkFieldColors(), modifier = Modifier.fillMaxWidth())
                }
                OutlinedButton(
                    onClick = { imgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (imagePath.isBlank()) "اختيار صورة الشريحة" else "✓ صورة محددة")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) return@Button
                    onSave(
                        HeroSlideEntity(
                            slideType = slideType,
                            contentType = if (slideType == "CONTENT") contentType else "AD",
                            contentId = if (slideType == "CONTENT") contentId else 0L,
                            title = title.trim(),
                            subtitle = subtitle.trim(),
                            badgeText = badgeText.trim(),
                            imagePath = imagePath,
                            buttonText = buttonText.trim().ifBlank { "مشاهدة الآن" },
                            actionUrl = actionUrl.trim(),
                            isActive = true,
                            sortOrder = nextSortOrder
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
            ) { Text("إضافة") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = CrispWhite) }
        }
    )
}

@Composable
fun OccasionsScreen(
    occasion: OccasionThemeConfig,
    onImportMedia: (Uri, String, (MediaFileEntity) -> Unit) -> Unit,
    onSaveOccasion: (OccasionThemeConfig) -> Unit,
    onRestoreOriginal: () -> Unit,
    onBack: () -> Unit
) {
    var cfg by remember { mutableStateOf(occasion) }
    var isDirty by remember { mutableStateOf(false) }
    LaunchedEffect(occasion) {
        if (!isDirty) cfg = occasion
    }

    var startDaysFromNow by remember { mutableStateOf("0") }
    var durationDays by remember { mutableStateOf("30") }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            onImportMedia(it, "audio") { m ->
                cfg = cfg.copy(ambientAudioPath = m.relativePath)
                isDirty = true
            }
        }
    }

    SectionGradientBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalScreenHeader(title = "المناسبات والزينة", subtitle = "تخصيص أجواء رمضان والمناسبات", onBack = onBack)

            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_ramadan_decor),
                    contentDescription = "معاينة أجواء رمضان",
                    modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(18.dp)),
                    contentScale = ContentScale.Crop
                )

                CinemaCard(modifier = Modifier.fillMaxWidth(), borderColor = RoyalGold.copy(alpha = 0.6f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("تفعيل وضع المناسبة", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                        Switch(checked = cfg.enabled, onCheckedChange = { cfg = cfg.copy(enabled = it); isDirty = true })
                    }
                    OutlinedTextField(
                        value = cfg.activeOccasionName,
                        onValueChange = { cfg = cfg.copy(activeOccasionName = it); isDirty = true },
                        label = { Text("اسم المناسبة") },
                        colors = abotalalDarkFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = cfg.greetingText,
                        onValueChange = { cfg = cfg.copy(greetingText = it); isDirty = true },
                        label = { Text("عبارة التهنئة") },
                        colors = abotalalDarkFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                CinemaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("التحكم المستقل بالعناصر (خفيفة الأداء)", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                    OccasionToggle("أجواء رمضان العامة", cfg.ramadanAtmosphere) { cfg = cfg.copy(ramadanAtmosphere = it); isDirty = true }
                    OccasionToggle("فوانيس رمضان المتحركة", cfg.lanternsEnabled) { cfg = cfg.copy(lanternsEnabled = it); isDirty = true }
                    OccasionToggle("إضاءة رمضانية دافئة", cfg.ramadanLighting) { cfg = cfg.copy(ramadanLighting = it); isDirty = true }
                    OccasionToggle("هلال رمضان", cfg.crescentMoon) { cfg = cfg.copy(crescentMoon = it); isDirty = true }
                    OccasionToggle("زخارف إسلامية", cfg.islamicPatterns) { cfg = cfg.copy(islamicPatterns = it); isDirty = true }
                    OccasionToggle("خلفية رمضانية رئيسية", cfg.ramadanBackdrop) { cfg = cfg.copy(ramadanBackdrop = it); isDirty = true }
                    OccasionToggle("مؤثرات بصرية خفيفة", cfg.visualEffects) { cfg = cfg.copy(visualEffects = it); isDirty = true }
                    OccasionToggle("ألوان رمضانية مخصصة", cfg.ramadanColorsEnabled) { cfg = cfg.copy(ramadanColorsEnabled = it); isDirty = true }
                    OccasionToggle("مؤثرات صوتية اختيارية", cfg.ambientAudioEnabled) { cfg = cfg.copy(ambientAudioEnabled = it); isDirty = true }
                    OutlinedButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (cfg.ambientAudioPath.isBlank()) "اختيار ملف صوتي للمناسبة" else "✓ ملف صوتي جاهز")
                    }
                }

                CinemaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("جدولة تاريخ البداية والنهاية", style = MaterialTheme.typography.titleSmall, color = RoyalGold)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startDaysFromNow,
                            onValueChange = { startDaysFromNow = it },
                            label = { Text("يبدأ بعد (أيام)") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = durationDays,
                            onValueChange = { durationDays = it },
                            label = { Text("المدة (أيام)") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val now = System.currentTimeMillis()
                            val startOffset = (startDaysFromNow.toLongOrNull() ?: 0L) * 86_400_000L
                            val dur = (durationDays.toLongOrNull() ?: 30L) * 86_400_000L
                            onSaveOccasion(cfg.copy(startDateMillis = now + startOffset, endDateMillis = now + startOffset + dur))
                            isDirty = false
                        },
                        modifier = Modifier.weight(1f).height(50.dp).testTag("save_occasion_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold)
                    ) { Text("حفظ وتطبيق", color = DeepNavyVoid, fontWeight = FontWeight.Black) }
                    OutlinedButton(
                        onClick = {
                            isDirty = false
                            onRestoreOriginal()
                        },
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) { Text("استعادة التصميم الأصلي") }
                }
            }
        }
    }
}

@Composable
private fun OccasionToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SoftSilver)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
