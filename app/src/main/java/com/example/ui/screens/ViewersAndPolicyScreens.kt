package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.CategoryEntity
import com.example.data.db.ViewerBehaviorEventEntity
import com.example.data.db.ViewerEntity
import com.example.data.db.ViewerSessionEntity
import com.example.data.db.ViewingPolicyEntity
import com.example.mikrotik.MikroTikActiveClient
import com.example.mikrotik.MikroTikTestResult
import com.example.ui.components.AbotalalScreenHeader
import com.example.ui.components.CinemaCard
import com.example.ui.components.EmptySectionCard
import com.example.ui.components.SectionGradientBackground
import com.example.ui.components.abotalalDarkFieldColors
import com.example.ui.theme.*
import com.example.ui.util.formatBytes
import com.example.ui.util.formatDurationSeconds
import com.example.ui.util.formatTimestamp
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Composable
fun ViewersScreen(
    viewers: List<ViewerEntity>,
    activeSessions: List<ViewerSessionEntity>,
    categories: List<CategoryEntity>,
    behaviorEvents: List<ViewerBehaviorEventEntity> = emptyList(),
    onToggleBlock: (ViewerEntity) -> Unit,
    onToggleChatBlock: (ViewerEntity) -> Unit,
    onUpdateSubscription: (ViewerEntity, String, Boolean) -> Unit,
    onUpdateBlockedCategories: (ViewerEntity, String) -> Unit,
    onDisconnectSession: (ViewerSessionEntity) -> Unit,
    onSendDirectMessage: (Long, String) -> Unit,
    onOpenSubscriptions: () -> Unit = {},
    onBack: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var messageTarget by remember { mutableStateOf<ViewerEntity?>(null) }
    var categoryTarget by remember { mutableStateOf<ViewerEntity?>(null) }
    var behaviorTarget by remember { mutableStateOf<ViewerEntity?>(null) }

    SectionGradientBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalScreenHeader(
                title = "إدارة المشاهدين والجلسات",
                subtitle = "متصل حالياً: ${activeSessions.size} | مسجل: ${viewers.size}",
                onBack = onBack,
                actions = {
                    Button(
                        onClick = onOpenSubscriptions,
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold)
                    ) { Text("الأكواد والحسابات", color = DeepNavyVoid, fontWeight = FontWeight.Black) }
                }
            )

            TabRow(selectedTabIndex = tab, containerColor = DeepNavySurface) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("المتصلون الآن (${activeSessions.size})") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("جميع الأجهزة (${viewers.size})") })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (tab == 0) {
                    if (activeSessions.isEmpty()) {
                        item { EmptySectionCard(Icons.Default.Devices, "لا يوجد مشاهدون متصلون حالياً", "عند فتح رابط الاستراحة من أي متصفح ستظهر جلسته هنا فوراً") }
                    } else {
                        items(activeSessions, key = { it.id }) { s ->
                            val viewer = viewers.firstOrNull { it.id == s.viewerId }
                            CinemaCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(viewer?.displayName ?: s.deviceName, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                                    Text(s.playbackState, style = MaterialTheme.typography.labelMedium, color = EmeraldSuccess)
                                }
                                Text("IP: ${s.ipAddress} | MAC: ${viewer?.macAddress?.ifBlank { "عبر MikroTik فقط" } ?: "-"}", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                                Text("الجهاز: ${s.deviceName} | المتصفح: ${s.browserInfo}", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                                Text("الدخول: ${formatTimestamp(s.startedAt)} | المدة: ${formatDurationSeconds((System.currentTimeMillis() - s.startedAt) / 1000)}", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                                if (s.currentContentTitle.isNotBlank()) {
                                    Text("يشاهد الآن: ${s.currentContentTitle}", style = MaterialTheme.typography.labelMedium, color = RoyalGold)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { onDisconnectSession(s) }) { Text("فصل الجلسة") }
                                    if (viewer != null) {
                                        OutlinedButton(onClick = { messageTarget = viewer }) { Text("رسالة مباشرة") }
                                        OutlinedButton(onClick = { onToggleBlock(viewer) }) {
                                            Text(if (viewer.isBlocked) "إلغاء الحظر" else "حظر", color = CinemaRedSoft)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(viewers, key = { it.id }) { v ->
                        CinemaCard(modifier = Modifier.fillMaxWidth(), borderColor = if (v.isBlocked) CinemaRed else SubtleBorder) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(v.displayName, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                                Text(v.subscriptionType, style = MaterialTheme.typography.labelMedium, color = RoyalGold)
                            }
                            Text("IP: ${v.ipAddress} | ${v.deviceName} (${v.browserInfo})", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                            if (v.phoneNumber.isNotBlank() || v.activatedCode.isNotBlank()) {
                                Text(
                                    "هاتف: ${v.phoneNumber.ifBlank { "-" }} | كود: ${v.activatedCode.ifBlank { "-" }} | ينتهي: ${if (v.expiresAt > 0) formatTimestamp(v.expiresAt) else "مفتوح"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoyalGoldBright
                                )
                            }
                            Text("إجمالي المشاهدة: ${formatDurationSeconds(v.totalWatchSeconds)} | آخر ظهور: ${formatTimestamp(v.lastSeenAt)}", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = v.isAllowed, onClick = { onUpdateSubscription(v, v.subscriptionType, !v.isAllowed) }, label = { Text(if (v.isAllowed) "مسموح" else "موقوف") })
                                FilterChip(selected = v.isChatBlocked, onClick = { onToggleChatBlock(v) }, label = { Text(if (v.isChatBlocked) "الشات محظور" else "الشات متاح") })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { behaviorTarget = v }, modifier = Modifier.weight(1f)) {
                                    Text("تحليل السلوك", color = RoyalGoldBright)
                                }
                                OutlinedButton(onClick = { categoryTarget = v }, modifier = Modifier.weight(1f)) { Text("الأقسام") }
                                OutlinedButton(onClick = { messageTarget = v }) { Text("رسالة") }
                                OutlinedButton(onClick = { onToggleBlock(v) }) {
                                    Text(if (v.isBlocked) "فك الحظر" else "حظر", color = CinemaRedSoft)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    messageTarget?.let { target ->
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { messageTarget = null },
            containerColor = DeepNavyCard,
            titleContentColor = CrispWhite,
            textContentColor = SoftSilver,
            title = { Text("رسالة مباشرة إلى ${target.displayName}") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("نص الرسالة") }, colors = abotalalDarkFieldColors(), modifier = Modifier.fillMaxWidth()) },
            confirmButton = { Button(onClick = { onSendDirectMessage(target.id, text); messageTarget = null }) { Text("إرسال") } },
            dismissButton = { TextButton(onClick = { messageTarget = null }) { Text("إلغاء") } }
        )
    }

    categoryTarget?.let { target ->
        val currentBlocked = remember(target) {
            runCatching { Json.decodeFromString<List<Long>>(target.blockedCategoryIdsJson) }.getOrDefault(emptyList()).toMutableStateList()
        }
        AlertDialog(
            onDismissRequest = { categoryTarget = null },
            containerColor = DeepNavyCard,
            titleContentColor = CrispWhite,
            textContentColor = SoftSilver,
            title = { Text("تقييد أقسام على ${target.displayName}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    categories.forEach { c ->
                        val isBlocked = c.id in currentBlocked
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(
                                checked = !isBlocked,
                                onCheckedChange = { allowed ->
                                    if (allowed) currentBlocked.remove(c.id) else if (c.id !in currentBlocked) currentBlocked.add(c.id)
                                }
                            )
                            Text(c.title)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateBlockedCategories(target, Json.encodeToString(currentBlocked.toList()))
                    categoryTarget = null
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { categoryTarget = null }) { Text("إلغاء") } }
        )
    }

    behaviorTarget?.let { target ->
        val viewerEvents = remember(behaviorEvents, target.id) {
            behaviorEvents.filter { it.viewerId == target.id }.sortedByDescending { it.createdAt }
        }
        val topCategories = remember(viewerEvents) {
            viewerEvents.filter { it.categoryTitle.isNotBlank() }
                .groupingBy { it.categoryTitle }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(5)
        }
        val topSubCategories = remember(viewerEvents) {
            viewerEvents.filter { it.subCategory.isNotBlank() }
                .groupingBy { it.subCategory }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(5)
        }
        val searches = remember(viewerEvents) {
            viewerEvents.filter { it.eventType == "SEARCH_QUERY" && it.queryText.isNotBlank() }
                .map { it.queryText }
                .distinct()
                .take(8)
        }
        val totalInteractions = viewerEvents.size
        val downloadsCount = viewerEvents.count { it.eventType == "DOWNLOAD_APP" || it.eventType == "DOWNLOAD_BOOK" }
        val playsCount = viewerEvents.count { it.eventType == "PLAY_START" }

        AlertDialog(
            onDismissRequest = { behaviorTarget = null },
            containerColor = DeepNavyCard,
            titleContentColor = CrispWhite,
            textContentColor = SoftSilver,
            title = { Text("تحليل سلوك واهتمامات: ${target.displayName}", color = RoyalGoldBright, fontWeight = FontWeight.Black) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "التفاعلات المسجلة: $totalInteractions | التشغيل: $playsCount | التحميلات: $downloadsCount | المشاهدة: ${formatDurationSeconds(target.totalWatchSeconds)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = RoyalBlueGlow
                    )
                    HorizontalDivider(color = SubtleBorder)
                    Text("أكثر الأقسام اهتماماً:", style = MaterialTheme.typography.titleSmall, color = RoyalGold)
                    if (topCategories.isEmpty()) {
                        Text("لا توجد بيانات أقسام كافية بعد", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    } else {
                        val maxCat = topCategories.maxOf { it.value }.coerceAtLeast(1)
                        topCategories.forEach { (catTitle, count) ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(catTitle, color = CrispWhite, style = MaterialTheme.typography.bodySmall)
                                    Text("$count تفاعل", color = RoyalGoldBright, style = MaterialTheme.typography.labelSmall)
                                }
                                LinearProgressIndicator(
                                    progress = { count.toFloat() / maxCat.toFloat() },
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                    color = RoyalBlueBright,
                                    trackColor = DeepNavyVoid
                                )
                            }
                        }
                    }
                    if (topSubCategories.isNotEmpty()) {
                        Text("التصنيفات الفرعية المفضلة:", style = MaterialTheme.typography.titleSmall, color = RoyalGold)
                        topSubCategories.forEach { (sub, c) ->
                            Text("• $sub ($c)", color = SoftSilver, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (searches.isNotEmpty()) {
                        Text("أحدث عمليات البحث:", style = MaterialTheme.typography.titleSmall, color = RoyalGold)
                        Text(searches.joinToString(" • "), color = EmeraldSuccess, style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider(color = SubtleBorder)
                    Text("السجل الزمني للنشاط:", style = MaterialTheme.typography.titleSmall, color = RoyalGold)
                    if (viewerEvents.isEmpty()) {
                        Text("لم يرسل هذا المستخدم أحداث سلوك بعد", color = MutedSlate, style = MaterialTheme.typography.bodySmall)
                    } else {
                        viewerEvents.take(20).forEach { ev ->
                            val desc = ev.contentTitle.ifBlank { ev.categoryTitle.ifBlank { ev.queryText } }
                            Text(
                                "• [${ev.eventType}] $desc (${formatTimestamp(ev.createdAt)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftSilver
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { behaviorTarget = null }) { Text("إغلاق") }
            }
        )
    }
}

@Composable
fun PolicyAndMikrotikScreen(
    policy: ViewingPolicyEntity,
    categories: List<CategoryEntity>,
    testResult: MikroTikTestResult?,
    hotspotClients: List<MikroTikActiveClient>,
    liveHostIp: String = "192.168.88.10",
    livePort: Int = 8080,
    onCopyScript: (String) -> Unit = {},
    onSavePolicy: (ViewingPolicyEntity) -> Unit,
    onTestMikrotik: (ViewingPolicyEntity) -> Unit,
    onPushRule: (ViewingPolicyEntity, String, String, String) -> Unit,
    rulesStatus: com.example.mikrotik.MikroTikRulesStatus? = null,
    mikrotikBusy: Boolean = false,
    onInspectRules: (ViewingPolicyEntity) -> Unit = {},
    onActivateAbotalal: (ViewingPolicyEntity, String, Int, Boolean, Boolean, String) -> Unit = { _, _, _, _, _, _ -> },
    onToggleRulesEnabled: (ViewingPolicyEntity, Boolean) -> Unit = { _, _ -> },
    onRemoveAllRules: (ViewingPolicyEntity) -> Unit = {},
    onBack: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var cfg by remember(policy) { mutableStateOf(policy) }
    var ruleIp by remember { mutableStateOf("") }
    var showConfirmPush by remember { mutableStateOf(false) }
    var showConfirmActivate by remember { mutableStateOf(false) }
    var showConfirmRemoveAll by remember { mutableStateOf(false) }
    var guideRosVersion by remember { mutableStateOf("v7") }
    var activateIncludeNat by remember { mutableStateOf(true) }
    var activateIncludeDns by remember { mutableStateOf(true) }
    var activateDnsDomain by remember { mutableStateOf("abotalal.tv") }

    val freeCats = remember(cfg) {
        runCatching { Json.decodeFromString<List<Long>>(cfg.freeCategoryIdsJson) }.getOrDefault(emptyList()).toMutableStateList()
    }

    SectionGradientBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalScreenHeader(title = "سياسة المشاهدة وMikroTik", subtitle = "المجاني / المدفوع / المختلط ودليل الراوتر", onBack = onBack)

            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CinemaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("نظام المشاهدة والاشتراكات", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("FREE" to "مجاني", "PAID" to "مدفوع", "HYBRID" to "مختلط").forEach { (k, label) ->
                            FilterChip(selected = cfg.mode == k, onClick = { cfg = cfg.copy(mode = k) }, label = { Text(label) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cfg.sessionValidityMinutes.toString(),
                            onValueChange = { cfg = cfg.copy(sessionValidityMinutes = it.toIntOrNull() ?: 240) },
                            label = { Text("صلاحية الجلسة (دقيقة)") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cfg.maxConcurrentSessions.toString(),
                            onValueChange = { cfg = cfg.copy(maxConcurrentSessions = it.toIntOrNull() ?: 100) },
                            label = { Text("الحد الأقصى للجلسات") },
                            colors = abotalalDarkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("إيقاف المشاهدة عند انتهاء الصلاحية", color = CrispWhite)
                        Switch(checked = cfg.stopOnExpiry, onCheckedChange = { cfg = cfg.copy(stopOnExpiry = it) })
                    }
                }

                if (cfg.mode == "HYBRID") {
                    CinemaCard(modifier = Modifier.fillMaxWidth()) {
                        Text("تحديد الأقسام المجانية (والباقي مدفوع)", style = MaterialTheme.typography.titleSmall, color = RoyalGold)
                        categories.forEach { c ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = c.id in freeCats,
                                    onCheckedChange = { checked ->
                                        if (checked && c.id !in freeCats) freeCats.add(c.id) else freeCats.remove(c.id)
                                        cfg = cfg.copy(freeCategoryIdsJson = Json.encodeToString(freeCats.toList()))
                                    }
                                )
                                Text(c.title, color = CrispWhite)
                            }
                        }
                    }
                }

                // Technical Honesty Card + MikroTik Integration
                CinemaCard(modifier = Modifier.fillMaxWidth(), borderColor = AmberWarning.copy(alpha = 0.7f)) {
                    Text("ملاحظة هندسية مهمة حول استهلاك الكرت", style = MaterialTheme.typography.titleSmall, color = AmberWarning)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "تغيير واجهة المتصفح وحدها لا يعفي حركة البيانات من رصيد كرت Hotspot. الإعفاء الفعلي يتطلب إعداد قوائم Address-Lists وقواعد Firewall Mangle / Walled Garden على راوتر MikroTik.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSilver
                    )
                }

                CinemaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("تكامل راوتر MikroTik RouterOS", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                        Switch(checked = cfg.mikrotikEnabled, onCheckedChange = { cfg = cfg.copy(mikrotikEnabled = it) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = cfg.mikrotikApiType == "BINARY", onClick = { cfg = cfg.copy(mikrotikApiType = "BINARY", mikrotikPort = 8728) }, label = { Text("RouterOS API (8728)") })
                        FilterChip(selected = cfg.mikrotikApiType == "REST", onClick = { cfg = cfg.copy(mikrotikApiType = "REST", mikrotikPort = 80) }, label = { Text("REST API v7+") })
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = cfg.mikrotikHost, onValueChange = { cfg = cfg.copy(mikrotikHost = it) }, label = { Text("IP الراوتر") }, colors = abotalalDarkFieldColors(), modifier = Modifier.weight(2f))
                        OutlinedTextField(value = cfg.mikrotikPort.toString(), onValueChange = { cfg = cfg.copy(mikrotikPort = it.toIntOrNull() ?: 8728) }, label = { Text("المنفذ") }, colors = abotalalDarkFieldColors(), modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = cfg.mikrotikUsername, onValueChange = { cfg = cfg.copy(mikrotikUsername = it) }, label = { Text("اسم المستخدم") }, colors = abotalalDarkFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = cfg.mikrotikPassword, onValueChange = { cfg = cfg.copy(mikrotikPassword = it) }, label = { Text("كلمة المرور") }, colors = abotalalDarkFieldColors(), modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = cfg.mikrotikFreeAddressList, onValueChange = { cfg = cfg.copy(mikrotikFreeAddressList = it) }, label = { Text("قائمة المجاني") }, colors = abotalalDarkFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = cfg.mikrotikHotspotServer, onValueChange = { cfg = cfg.copy(mikrotikHotspotServer = it) }, label = { Text("خادم Hotspot") }, colors = abotalalDarkFieldColors(), modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onTestMikrotik(cfg) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                    ) { Text("اختبار الاتصال بالراوتر وفحص الصلاحيات") }

                    if (testResult != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(testResult.message, color = if (testResult.success) EmeraldSuccess else CinemaRedSoft, style = MaterialTheme.typography.bodySmall)
                        if (testResult.success) {
                            Text(
                                "الهوية: ${testResult.routerIdentity} | RouterOS: ${testResult.routerOsVersion} | اللوحة: ${testResult.boardName} | عملاء Hotspot: ${testResult.activeHotspotCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSilver
                            )
                        }
                    }

                    if (hotspotClients.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("متصلو Hotspot النشطون (${hotspotClients.size}):", style = MaterialTheme.typography.labelMedium, color = RoyalGold)
                        hotspotClients.take(5).forEach { hc ->
                            Text("• ${hc.user} | ${hc.address} | MAC: ${hc.macAddress}", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = ruleIp, onValueChange = { ruleIp = it }, label = { Text("IP لإضافته لقائمة المجاني") }, colors = abotalalDarkFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { if (ruleIp.isNotBlank()) showConfirmPush = true }) { Text("إضافة قاعدة", color = CrispWhite) }
                    }
                }

                // Direct One-Click MikroTik Activation & Full Rules Control
                CinemaCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldSuccess.copy(alpha = 0.7f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("التفعيل والتحكم المباشر في MikroTik", style = MaterialTheme.typography.titleMedium, color = EmeraldBright, fontWeight = FontWeight.Black)
                        if (mikrotikBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = RoyalGoldBright, strokeWidth = 2.dp)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "أضف قواعد الاستراحة (Walled Garden + Address List + DNS + NAT + Queue) مباشرة إلى الراوتر من داخل التطبيق، أو أوقفها مؤقتاً أو احذفها بالكامل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSilver
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = activateDnsDomain,
                        onValueChange = { activateDnsDomain = it },
                        label = { Text("اسم النطاق المحلي (DNS Static)") },
                        singleLine = true,
                        colors = abotalalDarkFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("إضافة NAT 80 ← $livePort (دخول بدون بورت)", color = CrispWhite, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(checked = activateIncludeNat, onCheckedChange = { activateIncludeNat = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("إضافة نطاق DNS محلي ($activateDnsDomain)", color = CrispWhite, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(checked = activateIncludeDns, onCheckedChange = { activateIncludeDns = it })
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { showConfirmActivate = true },
                        enabled = !mikrotikBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.RocketLaunch, contentDescription = null, tint = DeepNavyVoid)
                        Spacer(Modifier.width(6.dp))
                        Text("تفعيل وإضافة قواعد الاستراحة مباشرة", color = DeepNavyVoid, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onInspectRules(cfg) },
                            enabled = !mikrotikBusy,
                            modifier = Modifier.weight(1f)
                        ) { Text("فحص القواعد", color = RoyalGoldBright) }
                        OutlinedButton(
                            onClick = { onToggleRulesEnabled(cfg, false) },
                            enabled = !mikrotikBusy,
                            modifier = Modifier.weight(1f)
                        ) { Text("إيقاف مؤقت", color = AmberWarning) }
                        OutlinedButton(
                            onClick = { onToggleRulesEnabled(cfg, true) },
                            enabled = !mikrotikBusy,
                            modifier = Modifier.weight(1f)
                        ) { Text("إعادة تفعيل", color = EmeraldBright) }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { showConfirmRemoveAll = true },
                        enabled = !mikrotikBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, tint = CinemaRedSoft)
                        Spacer(Modifier.width(6.dp))
                        Text("حذف جميع قواعد ABOTALAL من الراوتر", color = CinemaRedSoft, fontWeight = FontWeight.Bold)
                    }

                    if (rulesStatus != null) {
                        Spacer(Modifier.height(8.dp))
                        Surface(color = DeepNavyVoid, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    rulesStatus.message,
                                    color = if (rulesStatus.success) EmeraldBright else CinemaRedSoft,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Black
                                )
                                rulesStatus.details.take(16).forEach { line ->
                                    Text(line, color = SoftSilver, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }

                // Interactive Copy-Ready MikroTik Setup Guide (RouterOS v6 & v7 Separate Scripts + Arabic Guide)
                CinemaCard(modifier = Modifier.fillMaxWidth(), borderColor = RoyalBlueBright.copy(alpha = 0.6f)) {
                    Text("دليل وأوامر إعداد راوتر MikroTik (v7 / v6)", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "سكربتات منفصلة ومتكاملة لـ RouterOS v7 و RouterOS v6 لتشغيل الاستراحة على $liveHostIp:$livePort مع خيار الدخول بدون بورت (NAT 80 ← $livePort) وإعفاء كامل من رصيد الكرت:",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSilver
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = guideRosVersion == "v7", onClick = { guideRosVersion = "v7" }, label = { Text("RouterOS v7 (الحديث)") })
                        FilterChip(selected = guideRosVersion == "v6", onClick = { guideRosVersion = "v6" }, label = { Text("RouterOS v6 (الكلاسيكي)") })
                    }
                    Spacer(Modifier.height(8.dp))
                    val hostTarget = liveHostIp.ifBlank { "192.168.88.10" }
                    val mikrotikScript = remember(guideRosVersion, hostTarget, livePort, cfg.mikrotikFreeAddressList, cfg.mikrotikHotspotServer, cfg.mikrotikPort) {
                        if (guideRosVersion == "v7") {
                            """
# === ABOTALAL TV — RouterOS v7 Complete Setup ===
# 1) Walled Garden (دخول مجاني بدون كرت)
/ip hotspot walled-garden ip
add action=accept comment="ABOTALAL_TV_FREE_MAIN" dst-address=$hostTarget dst-port=$livePort protocol=tcp
add action=accept comment="ABOTALAL_TV_FREE_80" dst-address=$hostTarget dst-port=80 protocol=tcp
/ip hotspot walled-garden
add action=allow comment="ABOTALAL_TV_DOMAIN" dst-host=abotalal.tv

# 2) Address List (قائمة السيرفر المجاني)
/ip firewall address-list
add address=$hostTarget list=${cfg.mikrotikFreeAddressList} comment="ABOTALAL_SERVER"

# 3) تحويل المنفذ 80 إلى $livePort (دخول بدون كتابة البورت)
/ip firewall nat
add chain=dstnat dst-address=$hostTarget protocol=tcp dst-port=80 action=dst-nat to-addresses=$hostTarget to-ports=$livePort comment="ABOTALAL_PORTLESS_80_TO_$livePort"

# 4) DNS Static (فتح الاستراحة عبر abotalal.tv)
/ip dns static
add name=abotalal.tv address=$hostTarget comment="ABOTALAL_TV_LOCAL_DNS"

# 5) Mangle + FastTrack Bypass + Queue (سرعة فائقة بدون سحب رصيد)
/ip firewall filter
add chain=forward action=accept dst-address-list=${cfg.mikrotikFreeAddressList} place-before=0 comment="ABOTALAL_BYPASS_FASTTRACK_DST"
add chain=forward action=accept src-address-list=${cfg.mikrotikFreeAddressList} place-before=0 comment="ABOTALAL_BYPASS_FASTTRACK_SRC"

/ip firewall mangle
add chain=prerouting dst-address=$hostTarget protocol=tcp dst-port=$livePort action=mark-packet new-packet-mark=abotalal_pkt passthrough=yes comment="ABOTALAL_IN"
add chain=postrouting src-address=$hostTarget protocol=tcp src-port=$livePort action=mark-packet new-packet-mark=abotalal_pkt passthrough=yes comment="ABOTALAL_OUT"

/queue simple
add name="ABOTALAL_TV_UNLIMITED" target="" packet-marks=abotalal_pkt max-limit=1000M/1000M priority=1/1 place-before=0 comment="ABOTALAL Local Bypass v7"

# 6) تفعيل REST API للربط مع التطبيق (v7)
/ip service set www port=80 disabled=no
/user group add name=abotalal_api policy=api,read,write,test,rest-api
                            """.trimIndent()
                        } else {
                            """
# === ABOTALAL TV — RouterOS v6 Complete Setup ===
# 1) Walled Garden IP للوصول بدون تسجيل دخول على v6
/ip hotspot walled-garden ip
add action=accept comment="ABOTALAL_TV_FREE_MAIN" disabled=no dst-address=$hostTarget dst-port=$livePort protocol=tcp server=${cfg.mikrotikHotspotServer}
add action=accept comment="ABOTALAL_TV_FREE_80" disabled=no dst-address=$hostTarget dst-port=80 protocol=tcp server=${cfg.mikrotikHotspotServer}
/ip hotspot walled-garden
add action=allow comment="ABOTALAL_TV_DOMAIN" dst-host=abotalal.tv

# 2) Address List
/ip firewall address-list
add address=$hostTarget list=${cfg.mikrotikFreeAddressList} comment="ABOTALAL_SERVER"

# 3) تحويل المنفذ 80 إلى $livePort (دخول عبر IP فقط بدون بورت)
/ip firewall nat
add chain=dstnat dst-address=$hostTarget protocol=tcp dst-port=80 action=dst-nat to-addresses=$hostTarget to-ports=$livePort comment="ABOTALAL_PORTLESS_80_TO_$livePort"

# 4) DNS Static (اسم نطاق محلي)
/ip dns static
add name=abotalal.tv address=$hostTarget comment="ABOTALAL_TV_LOCAL_DNS"

# 5) Mangle + Simple Queue (أولوية محلية عالية)
/ip firewall mangle
add action=mark-connection chain=forward comment="ABOTALAL_CONN" dst-address=$hostTarget new-connection-mark=abotalal_conn passthrough=yes
add action=mark-packet chain=forward connection-mark=abotalal_conn new-packet-mark=abotalal_pkt passthrough=no

/queue simple
add max-limit=500M/500M name="ABOTALAL_TV_FREE_QUEUE" packet-marks=abotalal_pkt target="" comment="ABOTALAL Local Bypass v6"

# 6) تفعيل منفذ API v6 (المنفذ الافتراضي 8728)
/ip service set api port=${cfg.mikrotikPort} disabled=no
/user group add name=abotalal_api policy=api,read,write,test
                            """.trimIndent()
                        }
                    }

                    Surface(
                        color = DeepNavyVoid,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = mikrotikScript,
                            color = EmeraldBright,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(mikrotikScript))
                            onCopyScript(mikrotikScript)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = DeepNavyVoid)
                        Spacer(Modifier.width(6.dp))
                        Text("نسخ سكربت MikroTik ($guideRosVersion)", color = DeepNavyVoid, fontWeight = FontWeight.Black)
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = SubtleBorder)
                    Spacer(Modifier.height(8.dp))
                    Text("خطوات الإعداد بالترتيب (دليل عربي شامل):", style = MaterialTheme.typography.titleSmall, color = RoyalGold)
                    Spacer(Modifier.height(4.dp))
                    val steps = listOf(
                        "1. ثبّت عنوان IP لهاتف الخادم من Winbox عبر IP → DHCP Server → Leases → Make Static (مثال: $hostTarget).",
                        "2. اختر إصدار الراوتر الصحيح أعلاه (v7 أو v6) ثم اضغط زر نسخ السكربت.",
                        "3. افتح New Terminal داخل Winbox والصق السكربت ثم اضغط Enter.",
                        "4. لتفعيل الدخول بدون رقم بورت: يكفي فتح http://$hostTarget أو http://abotalal.tv وستحوّله قاعدة NAT تلقائياً إلى المنفذ $livePort.",
                        "5. الفرق بين v6 و v7: في v6 يُستخدم Binary API على المنفذ 8728، وفي v7 يمكنك استخدام REST API عبر www (منفذ 80) بالإضافة إلى API 8728.",
                        "6. أضف زر الاستراحة داخل صفحة Hotspot login.html برابط <a href=\"http://$hostTarget\">دخول استراحة ABOTALAL TV</a>."
                    )
                    steps.forEach { step ->
                        Text(step, style = MaterialTheme.typography.bodySmall, color = SoftSilver, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }

                Button(
                    onClick = { onSavePolicy(cfg) },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                ) { Text("حفظ السياسة وإعدادات التكامل") }
            }
        }
    }

    if (showConfirmPush) {
        AlertDialog(
            onDismissRequest = { showConfirmPush = false },
            containerColor = DeepNavyCard,
            titleContentColor = CrispWhite,
            textContentColor = SoftSilver,
            title = { Text("تأكيد تعديل إعدادات MikroTik") },
            text = { Text("سيتم إرسال أمر إضافة العنوان $ruleIp إلى قائمة Firewall Address-List المسماة (${cfg.mikrotikFreeAddressList}). هل توافق على التنفيذ؟") },
            confirmButton = {
                Button(onClick = {
                    onPushRule(cfg, cfg.mikrotikFreeAddressList, ruleIp.trim(), "ABOTALAL_TV_FREE")
                    showConfirmPush = false
                }) { Text("نعم، نفّذ الآن") }
            },
            dismissButton = { TextButton(onClick = { showConfirmPush = false }) { Text("إلغاء") } }
        )
    }

    if (showConfirmActivate) {
        val targetIp = liveHostIp.ifBlank { "192.168.88.10" }
        AlertDialog(
            onDismissRequest = { showConfirmActivate = false },
            containerColor = DeepNavyCard,
            titleContentColor = EmeraldBright,
            textContentColor = SoftSilver,
            title = { Text("تأكيد تفعيل الاستراحة في MikroTik") },
            text = {
                Text("سيتم الاتصال براوتر ${cfg.mikrotikHost}:${cfg.mikrotikPort} وإضافة قواعد ABOTALAL TV الكاملة لخادم الاستراحة ($targetIp:$livePort) بعد تنظيف أي قواعد مكررة سابقة. هل تريد المتابعة؟")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onActivateAbotalal(cfg, targetIp, livePort, activateIncludeNat, activateIncludeDns, activateDnsDomain)
                        showConfirmActivate = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                ) { Text("تفعيل الآن", color = DeepNavyVoid, fontWeight = FontWeight.Black) }
            },
            dismissButton = { TextButton(onClick = { showConfirmActivate = false }) { Text("إلغاء") } }
        )
    }

    if (showConfirmRemoveAll) {
        AlertDialog(
            onDismissRequest = { showConfirmRemoveAll = false },
            containerColor = DeepNavyCard,
            titleContentColor = CinemaRedSoft,
            textContentColor = SoftSilver,
            title = { Text("تأكيد حذف جميع قواعد الاستراحة") },
            text = { Text("سيتم حذف كل القواعد التي تحمل الوسم ABOTALAL من راوتر ${cfg.mikrotikHost}. هل أنت متأكد؟") },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveAllRules(cfg)
                        showConfirmRemoveAll = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                ) { Text("نعم، احذف الكل", fontWeight = FontWeight.Black) }
            },
            dismissButton = { TextButton(onClick = { showConfirmRemoveAll = false }) { Text("إلغاء") } }
        )
    }
}
