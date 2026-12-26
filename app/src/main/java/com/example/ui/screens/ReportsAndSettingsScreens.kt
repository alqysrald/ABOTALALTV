package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.example.BuildConfig
import com.example.data.db.*
import com.example.data.model.ServerRuntimeStatus
import com.example.data.model.ServerSettingsConfig
import com.example.network.NetworkStatusInfo
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.util.formatBytes
import com.example.ui.util.formatDurationSeconds
import com.example.ui.util.formatTimestamp

@Composable
fun ReportsScreen(
    statistics: List<StatisticsEntity>,
    series: List<SeriesEntity>,
    movies: List<MovieEntity>,
    topEpisodes: List<EpisodeEntity>,
    viewers: List<ViewerEntity>,
    activeSessions: List<ViewerSessionEntity>,
    messages: List<MessageEntity>,
    notifications: List<NotificationEntity>,
    behaviorEvents: List<ViewerBehaviorEventEntity> = emptyList(),
    onBack: () -> Unit
) {
    var periodIndex by remember { mutableIntStateOf(0) } // 0=يومي, 1=أسبوعي, 2=شهري
    val sliceDays = when (periodIndex) {
        0 -> 1
        1 -> 7
        else -> 30
    }
    val periodStats = statistics.take(sliceDays)
    val totalViews = periodStats.sumOf { it.totalViews }
    val watchSeconds = periodStats.sumOf { it.totalWatchSeconds }
    val bytesServed = periodStats.sumOf { it.totalBytesServed }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(title = "التقارير والإحصائيات", subtitle = "بيانات حقيقية من قاعدة البيانات", onBack = onBack)

            TabRow(selectedTabIndex = periodIndex, containerColor = IceCardSurface, contentColor = RoyalBlueDeep) {
                Tab(selected = periodIndex == 0, onClick = { periodIndex = 0 }, text = { Text("يومي", fontWeight = FontWeight.Bold) })
                Tab(selected = periodIndex == 1, onClick = { periodIndex = 1 }, text = { Text("أسبوعي", fontWeight = FontWeight.Bold) })
                Tab(selected = periodIndex == 2, onClick = { periodIndex = 2 }, text = { Text("شهري", fontWeight = FontWeight.Bold) })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        TelemetryMetricTile("إجمالي المشاهدات", "$totalViews", Icons.Default.Visibility, RoyalBlueBright, Modifier.weight(1f))
                        TelemetryMetricTile("المشاهدون الحاليون", "${activeSessions.size}", Icons.Default.People, EmeraldSuccess, Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        TelemetryMetricTile("ساعات المشاهدة", formatDurationSeconds(watchSeconds), Icons.Default.Schedule, RoyalGold, Modifier.weight(1f))
                        TelemetryMetricTile("استهلاك البيانات", formatBytes(bytesServed), Icons.Default.DataUsage, RoyalBlueGlow, Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        TelemetryMetricTile("عدد المستخدمين", "${viewers.size}", Icons.Default.Devices, AmberWarning, Modifier.weight(1f))
                        TelemetryMetricTile("الرسائل / الإشعارات", "${messages.size} / ${notifications.size}", Icons.Default.Notifications, RoyalGoldBright, Modifier.weight(1f))
                    }
                }

                item {
                    BlueHeaderFormCard(title = "أكثر المسلسلات مشاهدة", icon = Icons.Default.Tv) {
                        val topSeries = series.sortedByDescending { it.viewCount }.take(5)
                        if (topSeries.isEmpty()) Text("لا توجد بيانات مشاهدة بعد", color = InkMuted, style = MaterialTheme.typography.bodySmall)
                        topSeries.forEach { s ->
                            Text("• ${s.title} (${s.viewCount} مشاهدة)", color = InkDark, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    BlueHeaderFormCard(title = "أكثر الأفلام مشاهدة", icon = Icons.Default.Movie) {
                        val topMovies = movies.sortedByDescending { it.viewCount }.take(5)
                        if (topMovies.isEmpty()) Text("لا توجد بيانات مشاهدة بعد", color = InkMuted, style = MaterialTheme.typography.bodySmall)
                        topMovies.forEach { m ->
                            Text("• ${m.title} (${m.viewCount} مشاهدة)", color = InkDark, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    BlueHeaderFormCard(title = "أكثر الحلقات مشاهدة", icon = Icons.Default.PlayCircle) {
                        if (topEpisodes.isEmpty()) Text("لا توجد بيانات مشاهدة بعد", color = InkMuted, style = MaterialTheme.typography.bodySmall)
                        topEpisodes.take(5).forEach { ep ->
                            Text("• الحلقة ${ep.episodeNumber}: ${ep.title} (${ep.viewCount} مشاهدة)", color = InkDark, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    val topCatInterests = remember(behaviorEvents) {
                        behaviorEvents.filter { it.categoryTitle.isNotBlank() }
                            .groupingBy { it.categoryTitle }
                            .eachCount()
                            .entries
                            .sortedByDescending { it.value }
                            .take(5)
                    }
                    val topSearchTerms = remember(behaviorEvents) {
                        behaviorEvents.filter { it.eventType == "SEARCH_QUERY" && it.queryText.isNotBlank() }
                            .groupingBy { it.queryText }
                            .eachCount()
                            .entries
                            .sortedByDescending { it.value }
                            .take(5)
                    }
                    BlueHeaderFormCard(title = "تحليل أنماط واهتمامات المشاهدين (${behaviorEvents.size} نشاط)", icon = Icons.Default.Psychology) {
                        if (behaviorEvents.isEmpty()) {
                            Text("ستظهر اهتمامات المشاهدين وكلمات البحث الأكثر طلباً بمجرد تصفحهم الاستراحة", color = InkMuted, style = MaterialTheme.typography.bodySmall)
                        } else {
                            if (topCatInterests.isNotEmpty()) {
                                Text("الأقسام الأكثر جذباً للمشاهدين:", color = RoyalBlueDeep, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                topCatInterests.forEach { (cat, cnt) ->
                                    Text("• $cat ($cnt تفاعل)", color = InkDark, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (topSearchTerms.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text("أكثر ما يبحث عنه المشاهدون:", color = RoyalBlueDeep, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(topSearchTerms.joinToString(" • ") { "${it.key} (${it.value})" }, color = CinemaRedDeep, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    serverSettings: ServerSettingsConfig,
    serverStatus: ServerRuntimeStatus,
    networkInfo: NetworkStatusInfo,
    hardwareInfo: Map<String, String>,
    activityLogs: List<ActivityLogEntity>,
    onSaveServerSettings: (ServerSettingsConfig) -> Unit,
    onUpdateEndpoint: (String, Int, String, Boolean) -> Unit,
    onResetEndpoint: () -> Unit,
    onTestServer: () -> Unit,
    onNavigatePolicy: () -> Unit,
    onNavigateIdentity: () -> Unit,
    onNavigateOccasions: () -> Unit,
    onNavigateAbout: () -> Unit,
    onChangePassword: (String, String) -> Unit,
    onLogoutAll: () -> Unit,
    onExportBackup: (Uri, Boolean) -> Unit,
    onRestoreBackup: (Uri) -> Unit,
    onClearLogs: () -> Unit,
    onBack: () -> Unit
) {
    var cfg by remember(serverSettings) { mutableStateOf(serverSettings) }
    var includeChatInBackup by remember { mutableStateOf(true) }
    var showChangePassDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let { onExportBackup(it, includeChatInBackup) }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onRestoreBackup(it) }
    }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(
                title = "الإعدادات العامة والنظام",
                subtitle = "الخادم، الـ IP، الأمان، النسخ الاحتياطي، والتشخيص",
                isServerLive = serverStatus.isRunning,
                onBack = onBack
            )

            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Server, HTTP Port, IP, Portless Toggle, Custom Lounge URL & Tests
                BlueHeaderFormCard(title = "إعدادات خادم البث والـ IP ورابط الاستراحة", icon = Icons.Default.Wifi) {
                    val previewHost = cfg.customLoungeAlias.trim().ifBlank { cfg.customHostIp.trim().ifBlank { networkInfo.localIpv4 } }
                    val previewPort = if (cfg.includePortInUrl && cfg.httpPort != 80) ":${cfg.httpPort}" else ""
                    val previewUrl = "http://$previewHost$previewPort"

                    Text("الرابط الفعلي للبث: ${serverStatus.loungeUrl}", color = RoyalBlueDeep, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                    Text("معاينة الرابط بعد الحفظ: $previewUrl", color = EmeraldSuccess, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Text("IP الجهاز المحلي التلقائي: ${networkInfo.localIpv4} • ${networkInfo.transportLabel}", color = InkMuted, style = MaterialTheme.typography.bodySmall)

                    if (networkInfo.allIpv4Addresses.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("العناوين المكتشفة على الشبكة (اضغط للاختيار):", color = InkMuted, style = MaterialTheme.typography.labelSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(networkInfo.allIpv4Addresses) { ip ->
                                FilterChip(
                                    selected = cfg.customHostIp == ip || (cfg.customHostIp.isBlank() && networkInfo.localIpv4 == ip),
                                    onClick = { cfg = cfg.copy(customHostIp = ip) },
                                    label = { Text(ip) }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = cfg.customHostIp,
                        onValueChange = { cfg = cfg.copy(customHostIp = it) },
                        label = { Text("تخصيص عنوان IP (اتركه فارغاً للتلقائي)") },
                        colors = abotalalLightFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cfg.httpPort.toString(),
                            onValueChange = { cfg = cfg.copy(httpPort = it.toIntOrNull() ?: 8080) },
                            label = { Text("منفذ HTTP") },
                            colors = abotalalLightFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cfg.customLoungeAlias,
                            onValueChange = { cfg = cfg.copy(customLoungeAlias = it) },
                            label = { Text("اسم نطاق أو رابط مخصص") },
                            colors = abotalalLightFieldColors(),
                            modifier = Modifier.weight(2f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = cfg.httpPort == 8080, onClick = { cfg = cfg.copy(httpPort = 8080) }, label = { Text("منفذ 8080 (مستقر)") })
                        FilterChip(selected = cfg.httpPort == 80, onClick = { cfg = cfg.copy(httpPort = 80, includePortInUrl = false) }, label = { Text("منفذ 80 (بدون رقم)") })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("إظهار رقم المنفذ (البورت) في رابط الاستراحة", color = InkDark, modifier = Modifier.weight(1f))
                        Switch(checked = cfg.includePortInUrl, onCheckedChange = { cfg = cfg.copy(includePortInUrl = it) })
                    }
                    if (!cfg.includePortInUrl || cfg.httpPort == 80) {
                        Text(
                            "ملاحظة: في أندرويد بدون روت قد يُمنع فتح المنفذ 80 مباشرة. نوصي بالبث على 8080 وتفعيل قاعدة التحويل NAT (80 ← 8080) من صفحة MikroTik.",
                            color = AmberWarning,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onUpdateEndpoint(cfg.customHostIp, cfg.httpPort, cfg.customLoungeAlias, cfg.includePortInUrl) },
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                            modifier = Modifier.weight(1f)
                        ) { Text("حفظ الرابط والـ IP") }
                        OutlinedButton(
                            onClick = {
                                cfg = cfg.copy(customHostIp = "", customLoungeAlias = "", includePortInUrl = true)
                                onResetEndpoint()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("حذف المخصص", color = CinemaRed) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onTestServer, modifier = Modifier.weight(1f)) { Text("اختبار الخادم والشبكة") }
                        OutlinedButton(onClick = onNavigatePolicy, modifier = Modifier.weight(1f)) { Text("اختبار الراوتر") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("تشغيل الخادم تلقائياً عند فتح التطبيق", color = InkDark)
                        Switch(checked = cfg.autoStartOnLaunch, onCheckedChange = { cfg = cfg.copy(autoStartOnLaunch = it) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("تفعيل قفل Wi-Fi والمعالج أثناء البث", color = InkDark)
                        Switch(checked = cfg.wakeLockEnabled, onCheckedChange = { cfg = cfg.copy(wakeLockEnabled = it) })
                    }
                }

                // Global Download Controls Card
                BlueHeaderFormCard(title = "التحكم العام بزر التحميل للمشاهدين", icon = Icons.Default.Download) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("تفعيل ميزة التحميل في الاستراحة وتطبيق المشاهد", color = InkDark, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Switch(checked = cfg.downloadsGlobalEnabled, onCheckedChange = { cfg = cfg.copy(downloadsGlobalEnabled = it) })
                    }
                    if (cfg.downloadsGlobalEnabled) {
                        Spacer(Modifier.height(6.dp))
                        Text("الوضع الافتراضي للتحميل (عند عدم تخصيص كل محتوى):", color = InkMuted, style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("FREE" to "مجاني للجميع", "PAID" to "مدفوع للمشتركين", "DISABLED" to "معطّل").forEach { (mode, label) ->
                                FilterChip(
                                    selected = cfg.downloadsDefaultMode == mode,
                                    onClick = { cfg = cfg.copy(downloadsDefaultMode = mode) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                    Text(
                        "يمكنك أيضاً تشغيل أو إيقاف زر التحميل وتحديد مجاني/مدفوع لكل مسلسل أو حلقة أو فيلم أو صوتية أو كتاب أو تطبيق بشكل مستقل.",
                        color = InkMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                // Storage, Video, Auto Notifications, Chat, Identity, Occasions
                BlueHeaderFormCard(title = "الفيديو، الإشعارات التلقائية، الدردشة والمناسبات", icon = Icons.Default.Tune) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cfg.maxUploadSizeMb.toString(),
                            onValueChange = { cfg = cfg.copy(maxUploadSizeMb = it.toIntOrNull() ?: 2048) },
                            label = { Text("حد الرفع (MB)") },
                            colors = abotalalLightFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cfg.defaultStreamQuality,
                            onValueChange = { cfg = cfg.copy(defaultStreamQuality = it) },
                            label = { Text("جودة البث") },
                            colors = abotalalLightFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("إشعار تلقائي عند إضافة محتوى جديد", color = InkDark)
                        Switch(checked = cfg.autoNotifyOnNewContent, onCheckedChange = { cfg = cfg.copy(autoNotifyOnNewContent = it) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("تفعيل قسم «الحلقات الجديدة المضافة»", color = InkDark)
                        Switch(checked = cfg.newEpisodesSectionEnabled, onCheckedChange = { cfg = cfg.copy(newEpisodesSectionEnabled = it) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("تفعيل المحادثات المباشرة", color = InkDark)
                        Switch(checked = cfg.chatEnabled, onCheckedChange = { cfg = cfg.copy(chatEnabled = it) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("تفعيل الإشعارات المحلية للعملاء", color = InkDark)
                        Switch(checked = cfg.notificationsEnabled, onCheckedChange = { cfg = cfg.copy(notificationsEnabled = it) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onNavigateIdentity, modifier = Modifier.weight(1f)) { Text("إعدادات الهوية") }
                        OutlinedButton(onClick = onNavigateOccasions, modifier = Modifier.weight(1f)) { Text("إعدادات المناسبات") }
                    }
                }

                Button(
                    onClick = { onSaveServerSettings(cfg) },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("حفظ جميع الإعدادات", fontWeight = FontWeight.Black) }

                // Security
                BlueHeaderFormCard(title = "الحماية والأمان", icon = Icons.Default.Security) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showChangePassDialog = true }, modifier = Modifier.weight(1f)) { Text("تغيير كلمة المرور") }
                        OutlinedButton(onClick = onLogoutAll, modifier = Modifier.weight(1f)) { Text("إنهاء كل الجلسات", color = CinemaRed) }
                    }
                }

                // Local Backup & Restore
                BlueHeaderFormCard(title = "النسخ الاحتياطي والاستعادة المحلية", icon = Icons.Default.Backup) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("تضمين سجل المحادثات في النسخة", color = InkDark)
                        Switch(checked = includeChatInBackup, onCheckedChange = { includeChatInBackup = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { exportLauncher.launch("abotalal_tv_backup_${System.currentTimeMillis()}.zip") },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                        ) { Text("تصدير نسخة") }
                        OutlinedButton(
                            onClick = { restoreLauncher.launch(arrayOf("application/zip", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) { Text("استعادة نسخة") }
                    }
                }

                // Error & Activity Logs
                BlueHeaderFormCard(title = "سجل النظام والأخطاء (${activityLogs.size})", icon = Icons.Default.History) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onClearLogs) { Text("مسح السجل", color = CinemaRed) }
                    }
                    activityLogs.take(15).forEach { log ->
                        Text(
                            "[${log.level}] ${log.action}: ${log.details} (${formatTimestamp(log.createdAt)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (log.level == "ERROR" || log.level == "SECURITY") CinemaRed else InkMuted
                        )
                    }
                }

                // Device, App & Developer Info
                BlueHeaderFormCard(title = "معلومات الجهاز وحول المطور", icon = Icons.Default.Info) {
                    hardwareInfo.forEach { (k, v) ->
                        Text("$k: $v", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                    }
                    Text("التطبيق: ABOTALAL TV (${BuildConfig.APPLICATION_ID}) v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = InkDark, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onNavigateAbout,
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("حول التطبيق وحقوق المطور والتواصل")
                    }
                }
            }
        }
    }

    if (showChangePassDialog) {
        var current by remember { mutableStateOf("") }
        var next by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePassDialog = false },
            containerColor = IceCardSurface,
            titleContentColor = InkDark,
            textContentColor = InkDark,
            title = { Text("تغيير كلمة مرور الإدارة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = current, onValueChange = { current = it }, label = { Text("كلمة المرور الحالية") }, colors = abotalalLightFieldColors())
                    OutlinedTextField(value = next, onValueChange = { next = it }, label = { Text("كلمة المرور الجديدة") }, colors = abotalalLightFieldColors())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onChangePassword(current, next)
                    showChangePassDialog = false
                }) { Text("تحديث") }
            },
            dismissButton = { TextButton(onClick = { showChangePassDialog = false }) { Text("إلغاء") } }
        )
    }
}
