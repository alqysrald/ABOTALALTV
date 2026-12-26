package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.model.ViewerAppControlConfig
import com.example.data.model.ViewerSectionControlConfig
import com.example.ui.components.AbotalalScreenHeader
import com.example.ui.components.CinemaCard
import com.example.ui.components.SectionGradientBackground
import com.example.ui.components.abotalalDarkFieldColors
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ViewerAppControlScreen(
    config: ViewerAppControlConfig,
    categories: List<CategoryEntity>,
    onSaveConfig: (ViewerAppControlConfig) -> Unit,
    onBack: () -> Unit
) {
    var draft by remember { mutableStateOf(config) }
    var isDirty by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0=الأقسام والعدد, 1=واجهة البداية, 2=الأزرار والإعلان

    // Ensure every real category has a corresponding ViewerSectionControlConfig entry
    LaunchedEffect(config, categories) {
        if (!isDirty) {
            val mergedSections = mergeCategoryControls(categories, config.sections, config.defaultHomeItemsPerSection)
            draft = config.copy(sections = mergedSections)
        }
    }

    val sections = remember(draft.sections, categories) {
        mergeCategoryControls(categories, draft.sections, draft.defaultHomeItemsPerSection)
    }

    fun updateSection(slug: String, transform: (ViewerSectionControlConfig) -> ViewerSectionControlConfig) {
        val nextList = sections.map { if (it.slug == slug) transform(it) else it }
        draft = draft.copy(sections = nextList)
        isDirty = true
    }

    fun moveSection(index: Int, delta: Int) {
        val target = index + delta
        if (target !in sections.indices) return
        val mutable = sections.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(target, item)
        draft = draft.copy(sections = mutable.mapIndexed { idx, s -> s.copy(sortOrder = idx) })
        isDirty = true
    }

    SectionGradientBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalScreenHeader(
                title = "التحكم الكامل بتطبيق المستخدم",
                subtitle = "إدارة الأزرار، ترتيب الأقسام، وعدد المحتوى في الرئيسية فورياً",
                onBack = onBack
            )

            // Instant Save & Push Bar
            Surface(
                color = DeepNavySurface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (isDirty) "توجد تعديلات غير محفوظة" else "متزامن مع جميع الأجهزة",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isDirty) AmberWarning else EmeraldBright,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            "تُطبّق التعديلات فورياً عبر Wi-Fi بدون إعادة تشغيل تطبيق المشاهد",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = {
                            val toSave = draft.copy(sections = sections)
                            onSaveConfig(toSave)
                            isDirty = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp).testTag("viewer_control_save_btn")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("حفظ وبث الآن", fontWeight = FontWeight.Black)
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab, containerColor = DeepNavyCard) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("الأقسام والعدد", fontWeight = FontWeight.Bold) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("واجهة البداية", fontWeight = FontWeight.Bold) })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("الأزرار والإعلان", fontWeight = FontWeight.Bold) })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        item {
                            CinemaCard(modifier = Modifier.fillMaxWidth(), borderColor = RoyalGold.copy(alpha = 0.6f)) {
                                Text("العدد الافتراضي للمحتوى في كل قسم بالرئيسية", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "هذا الإعداد يتحكم بعدد العناصر الظاهرة في الصفحة الرئيسية فقط — عند فتح القسم من الداخل تظهر جميع العناصر كاملة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftSilver
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        "${draft.defaultHomeItemsPerSection} عناصر",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CrispWhite,
                                        fontWeight = FontWeight.Black
                                    )
                                    Slider(
                                        value = draft.defaultHomeItemsPerSection.toFloat(),
                                        onValueChange = {
                                            val v = it.toInt().coerceIn(2, 30)
                                            draft = draft.copy(defaultHomeItemsPerSection = v)
                                            isDirty = true
                                        },
                                        valueRange = 2f..30f,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val v = draft.defaultHomeItemsPerSection
                                        draft = draft.copy(sections = sections.map { it.copy(homeItemLimit = v) })
                                        isDirty = true
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("تطبيق العدد (${draft.defaultHomeItemsPerSection}) على جميع الأقسام", color = RoyalGoldBright)
                                }
                            }
                        }

                        itemsIndexed(sections, key = { _, s -> s.slug }) { idx, sec ->
                            val cat = categories.firstOrNull { it.slug == sec.slug }
                            val catDefaultTitle = cat?.title ?: sec.slug
                            CinemaCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = if (sec.isVisibleOnHome) RoyalBlueBright.copy(alpha = 0.6f) else SubtleBorder
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = RoyalBlue,
                                        shape = CircleShape,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("${idx + 1}", color = CrispWhite, fontWeight = FontWeight.Black)
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sec.customTitle.ifBlank { catDefaultTitle }, color = CrispWhite, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(catDefaultTitle, style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                                    }
                                    IconButton(
                                        onClick = { moveSection(idx, -1) },
                                        enabled = idx > 0
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "رفع الترتيب", tint = if (idx > 0) RoyalGoldBright else MutedSlate)
                                    }
                                    IconButton(
                                        onClick = { moveSection(idx, 1) },
                                        enabled = idx < sections.lastIndex
                                    ) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "خفض الترتيب", tint = if (idx < sections.lastIndex) RoyalGoldBright else MutedSlate)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = sec.customTitle,
                                    onValueChange = { updateSection(sec.slug) { cur -> cur.copy(customTitle = it) } },
                                    label = { Text("عنوان مخصص للقسم (اختياري)") },
                                    singleLine = true,
                                    colors = abotalalDarkFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("إظهار في الرئيسية", color = CrispWhite, style = MaterialTheme.typography.bodySmall)
                                    Switch(
                                        checked = sec.isVisibleOnHome,
                                        onCheckedChange = { updateSection(sec.slug) { cur -> cur.copy(isVisibleOnHome = it) } }
                                    )
                                    Text("في الأقسام", color = CrispWhite, style = MaterialTheme.typography.bodySmall)
                                    Switch(
                                        checked = sec.isVisibleInDirectory,
                                        onCheckedChange = { updateSection(sec.slug) { cur -> cur.copy(isVisibleInDirectory = it) } }
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("عدد العناصر في الرئيسية:", color = RoyalGold, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        IconButton(
                                            onClick = { updateSection(sec.slug) { cur -> cur.copy(homeItemLimit = (cur.homeItemLimit - 1).coerceAtLeast(1)) } },
                                            modifier = Modifier.clip(CircleShape).background(DeepNavyElevated)
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "إنقاص العدد", tint = CrispWhite)
                                        }
                                        Text(
                                            text = sec.homeItemLimit.toString(),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = CrispWhite,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.widthIn(min = 28.dp)
                                        )
                                        IconButton(
                                            onClick = { updateSection(sec.slug) { cur -> cur.copy(homeItemLimit = (cur.homeItemLimit + 1).coerceAtMost(40)) } },
                                            modifier = Modifier.clip(CircleShape).background(RoyalBlue)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "زيادة العدد", tint = CrispWhite)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("HORIZONTAL" to "أفقي", "GRID" to "شبكة", "VERTICAL" to "قائمة عمودية").forEach { (k, label) ->
                                        FilterChip(
                                            selected = sec.layoutStyle == k,
                                            onClick = { updateSection(sec.slug) { cur -> cur.copy(layoutStyle = k) } },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        item {
                            CinemaCard(modifier = Modifier.fillMaxWidth()) {
                                Text("نصوص وأزرار شاشة البداية (Portal)", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = draft.portalWelcomeTitle,
                                    onValueChange = { draft = draft.copy(portalWelcomeTitle = it); isDirty = true },
                                    label = { Text("عنوان الترحيب الرئيسي") },
                                    colors = abotalalDarkFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = draft.portalWelcomeSubtitle,
                                    onValueChange = { draft = draft.copy(portalWelcomeSubtitle = it); isDirty = true },
                                    label = { Text("العنوان الفرعي") },
                                    colors = abotalalDarkFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = SubtleBorder)
                                Spacer(Modifier.height(10.dp))

                                val order = draft.portalButtonOrder.ifEmpty { listOf("ENTER", "LOGIN", "REGISTER") }
                                Text("ترتيب وتسمية الأزرار الثلاثة:", style = MaterialTheme.typography.titleSmall, color = CrispWhite)
                                Spacer(Modifier.height(8.dp))
                                order.forEachIndexed { idx, key ->
                                    val (enabled, labelText, onToggle, onLabel) = when (key) {
                                        "ENTER" -> Quadruple(
                                            draft.showEnterLoungeBtn,
                                            draft.enterLoungeBtnLabel,
                                            { v: Boolean -> draft = draft.copy(showEnterLoungeBtn = v); isDirty = true },
                                            { t: String -> draft = draft.copy(enterLoungeBtnLabel = t); isDirty = true }
                                        )
                                        "LOGIN" -> Quadruple(
                                            draft.showLoginBtn,
                                            draft.loginBtnLabel,
                                            { v: Boolean -> draft = draft.copy(showLoginBtn = v); isDirty = true },
                                            { t: String -> draft = draft.copy(loginBtnLabel = t); isDirty = true }
                                        )
                                        else -> Quadruple(
                                            draft.showRegisterBtn,
                                            draft.registerBtnLabel,
                                            { v: Boolean -> draft = draft.copy(showRegisterBtn = v); isDirty = true },
                                            { t: String -> draft = draft.copy(registerBtnLabel = t); isDirty = true }
                                        )
                                    }
                                    Surface(
                                        color = DeepNavyElevated,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, SubtleBorder),
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    when (key) {
                                                        "ENTER" -> "زر دخول الاستراحة"
                                                        "LOGIN" -> "زر دخول المشتركين"
                                                        else -> "زر الاشتراك"
                                                    },
                                                    color = RoyalGoldBright,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(
                                                    onClick = {
                                                        val m = order.toMutableList()
                                                        val tmp = m[idx - 1]; m[idx - 1] = m[idx]; m[idx] = tmp
                                                        draft = draft.copy(portalButtonOrder = m); isDirty = true
                                                    },
                                                    enabled = idx > 0
                                                ) { Icon(Icons.Default.ArrowUpward, contentDescription = "رفع", tint = CrispWhite) }
                                                IconButton(
                                                    onClick = {
                                                        val m = order.toMutableList()
                                                        val tmp = m[idx + 1]; m[idx + 1] = m[idx]; m[idx] = tmp
                                                        draft = draft.copy(portalButtonOrder = m); isDirty = true
                                                    },
                                                    enabled = idx < order.lastIndex
                                                ) { Icon(Icons.Default.ArrowDownward, contentDescription = "خفض", tint = CrispWhite) }
                                                Switch(checked = enabled, onCheckedChange = onToggle)
                                            }
                                            OutlinedTextField(
                                                value = labelText,
                                                onValueChange = onLabel,
                                                label = { Text("نص الزر") },
                                                singleLine = true,
                                                colors = abotalalDarkFieldColors(),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            CinemaCard(modifier = Modifier.fillMaxWidth()) {
                                Text("صلاحيات الزوار", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                                ViewerToggleRow("السماح للزوار بالمشاهدة بدون تسجيل", draft.allowGuestWatch) {
                                    draft = draft.copy(allowGuestWatch = it); isDirty = true
                                }
                                ViewerToggleRow("السماح للزوار بالتحميل", draft.allowGuestDownload) {
                                    draft = draft.copy(allowGuestDownload = it); isDirty = true
                                }
                            }
                        }
                    }

                    2 -> {
                        item {
                            CinemaCard(modifier = Modifier.fillMaxWidth()) {
                                Text("شريط الإعلانات العلوي في تطبيق المستخدم", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                                ViewerToggleRow("تفعيل شريط الإعلانات في الرئيسية", draft.showAnnouncementBar) {
                                    draft = draft.copy(showAnnouncementBar = it); isDirty = true
                                }
                                OutlinedTextField(
                                    value = draft.announcementBarText,
                                    onValueChange = { draft = draft.copy(announcementBarText = it); isDirty = true },
                                    label = { Text("نص الإعلان أو الترحيب المتحرك") },
                                    colors = abotalalDarkFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = draft.announcementBarColorHex,
                                    onValueChange = { draft = draft.copy(announcementBarColorHex = it); isDirty = true },
                                    label = { Text("لون الشريط (HEX)") },
                                    singleLine = true,
                                    colors = abotalalDarkFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        item {
                            CinemaCard(modifier = Modifier.fillMaxWidth()) {
                                Text("التحكم بإظهار وإخفاء الأزرار والعناصر", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                                ViewerToggleRow("زر البحث", draft.showSearchButton) { draft = draft.copy(showSearchButton = it); isDirty = true }
                                ViewerToggleRow("زر الإشعارات", draft.showNotificationsButton) { draft = draft.copy(showNotificationsButton = it); isDirty = true }
                                ViewerToggleRow("أزرار المفضلة", draft.showFavoritesButton) { draft = draft.copy(showFavoritesButton = it); isDirty = true }
                                ViewerToggleRow("أزرار التحميل السريع", draft.showDownloadButtons) { draft = draft.copy(showDownloadButtons = it); isDirty = true }
                                ViewerToggleRow("أزرار المشاركة", draft.showShareButtons) { draft = draft.copy(showShareButtons = it); isDirty = true }
                                ViewerToggleRow("السلايدر الرئيسي (Hero Slider)", draft.showHeroSliderOnHome) { draft = draft.copy(showHeroSliderOnHome = it); isDirty = true }
                                ViewerToggleRow("شريط أيقونات الأقسام", draft.showCategoriesBarOnHome) { draft = draft.copy(showCategoriesBarOnHome = it); isDirty = true }
                                ViewerToggleRow("شارة البث المباشر في الرئيسية", draft.showLiveBadgeOnHome) { draft = draft.copy(showLiveBadgeOnHome = it); isDirty = true }
                                ViewerToggleRow("التقييمات على البطاقات", draft.showRatingsOnCards) { draft = draft.copy(showRatingsOnCards = it); isDirty = true }
                                ViewerToggleRow("الشارات (جديد / VIP / HD)", draft.showBadgesOnCards) { draft = draft.copy(showBadgesOnCards = it); isDirty = true }
                                ViewerToggleRow("تصميم بطاقات مدمج في الرئيسية", draft.compactHomeCards) { draft = draft.copy(compactHomeCards = it); isDirty = true }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = CrispWhite, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private data class Quadruple(
    val first: Boolean,
    val second: String,
    val third: (Boolean) -> Unit,
    val fourth: (String) -> Unit
)

private fun mergeCategoryControls(
    categories: List<CategoryEntity>,
    saved: List<ViewerSectionControlConfig>,
    defaultLimit: Int
): List<ViewerSectionControlConfig> {
    val bySlug = saved.associateBy { it.slug }
    val merged = categories.sortedBy { it.sortOrder }.mapIndexed { idx, cat ->
        bySlug[cat.slug] ?: ViewerSectionControlConfig(
            slug = cat.slug,
            customTitle = "",
            isVisibleOnHome = cat.isVisible && cat.isEnabled,
            isVisibleInDirectory = cat.isVisible && cat.isEnabled,
            homeItemLimit = defaultLimit,
            layoutStyle = if (cat.displayStyle == "LIST") "VERTICAL" else "HORIZONTAL",
            sortOrder = idx
        )
    }
    return merged.sortedBy { it.sortOrder }
}
