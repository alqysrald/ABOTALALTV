package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.example.data.db.LiveChannelEntity
import com.example.data.db.MediaFileEntity
import com.example.data.db.MovieEntity
import com.example.data.model.LiveStudioOverlayConfig
import com.example.data.model.ServerRuntimeStatus
import com.example.data.model.StudioScheduleItem
import com.example.server.ScreenBroadcastState
import com.example.server.StreamingForegroundService
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.util.formatBytes
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveBroadcastStudioScreen(
    overlayConfig: LiveStudioOverlayConfig,
    screenState: ScreenBroadcastState,
    latestScreenFrame: ByteArray?,
    serverStatus: ServerRuntimeStatus,
    resolveLocalFile: (String) -> File?,
    onImportMedia: (Uri, String, (MediaFileEntity) -> Unit) -> Unit,
    onSaveOverlay: (LiveStudioOverlayConfig) -> Unit,
    onSetPaused: (Boolean) -> Unit,
    onStopScreenBroadcast: () -> Unit,
    availableMovies: List<MovieEntity> = emptyList(),
    availableChannels: List<LiveChannelEntity> = emptyList(),
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var cfg by remember { mutableStateOf(overlayConfig) }
    var isDirty by remember { mutableStateOf(false) }
    LaunchedEffect(overlayConfig) {
        if (!isDirty) cfg = overlayConfig
    }
    var newTickerText by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0=المصدر, 1=شريط الأخبار, 2=الشعار والهوية, 3=طبقة PIP

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            StreamingForegroundService.startScreenProjection(
                context = context,
                resultCode = result.resultCode,
                data = result.data!!,
                fps = cfg.screenFps,
                quality = cfg.screenQuality,
                maxWidth = cfg.screenMaxWidth
            )
            cfg = cfg.copy(activeSourceType = "SCREEN", isLiveOnAir = true)
            isDirty = false
            onSaveOverlay(cfg)
        }
    }

    val localVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            onImportMedia(it, "videos") { m ->
                cfg = cfg.copy(activeSourceType = "LOCAL_VIDEO", activeSourceLocalPath = m.relativePath)
                isDirty = true
            }
        }
    }
    val localAudioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            onImportMedia(it, "audio") { m ->
                cfg = cfg.copy(activeSourceType = "AUDIO", activeSourceLocalPath = m.relativePath)
                isDirty = true
            }
        }
    }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            onImportMedia(it, "posters") { m ->
                cfg = cfg.copy(logoPath = m.relativePath, logoEnabled = true)
                isDirty = true
            }
        }
    }
    val pipMediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            val mime = context.contentResolver.getType(it).orEmpty()
            val folder = when {
                mime.startsWith("video") -> "videos"
                mime.startsWith("audio") -> "audio"
                else -> "posters"
            }
            val type = when {
                mime.startsWith("video") -> "VIDEO"
                mime.startsWith("audio") -> "AUDIO"
                else -> "IMAGE"
            }
            onImportMedia(it, folder) { m ->
                cfg = cfg.copy(overlayMediaPath = m.relativePath, overlayMediaType = type, overlayMediaEnabled = true)
                isDirty = true
            }
        }
    }
    val scheduleVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            onImportMedia(it, "videos") { m ->
                val item = StudioScheduleItem(
                    id = UUID.randomUUID().toString(),
                    title = m.fileName.substringBeforeLast('.'),
                    sourceType = "LOCAL_VIDEO",
                    localPath = m.relativePath,
                    durationSec = 0,
                    enabled = true
                )
                cfg = cfg.copy(scheduleQueue = cfg.scheduleQueue + item)
                isDirty = true
            }
        }
    }
    var newScheduleTitle by remember { mutableStateOf("") }
    var newScheduleUrl by remember { mutableStateOf("") }
    var showContentPickerDialog by remember { mutableStateOf(false) }

    val isOnAir = cfg.isLiveOnAir || screenState.isCapturing

    SectionGradientBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalScreenHeader(
                title = "استوديو البث المباشر",
                subtitle = if (isOnAir) "على الهواء الآن • ${serverStatus.loungeUrl}/live/studio/screen.mjpg" else "بث الشاشة / فيديو / رابط / صوت + شريط أخبار وشعار",
                onBack = onBack,
                actions = {
                    Surface(
                        color = if (isOnAir) CinemaRed else DeepNavyElevated,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, if (isOnAir) CrispWhite.copy(alpha = 0.5f) else SubtleBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isOnAir) CrispWhite else MutedSlate)
                            )
                            Text(
                                text = if (isOnAir) "LIVE" else "جاهز",
                                color = CrispWhite,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            )

            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Preview Monitor Canvas
                StudioLivePreviewCanvas(
                    cfg = cfg,
                    screenState = screenState,
                    latestScreenFrame = latestScreenFrame,
                    resolveLocalFile = resolveLocalFile
                )

                // Primary ON AIR / Instant Push Bar
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onSaveOverlay(cfg)
                            isDirty = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (isOnAir) CinemaRed else RoyalBlue),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.4f).height(50.dp).testTag("studio_apply_live_btn")
                    ) {
                        Icon(Icons.Default.Sensors, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isOnAir) "تحديث فوري للمشاهدين" else "حفظ وتجهيز الاستوديو",
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                    Button(
                        onClick = {
                            val next = !cfg.isLiveOnAir
                            cfg = cfg.copy(isLiveOnAir = next)
                            isDirty = false
                            if (!next && screenState.isCapturing) {
                                onStopScreenBroadcast()
                            }
                            onSaveOverlay(cfg)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (cfg.isLiveOnAir) AmberWarning else EmeraldSuccess),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("studio_toggle_on_air_btn")
                    ) {
                        Text(
                            if (cfg.isLiveOnAir) "إيقاف البث" else "بث على الهواء",
                            color = DeepNavyVoid,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                }

                // Studio Tabs
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = DeepNavySurface,
                    edgePadding = 4.dp,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp))
                ) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("مصدر البث", fontWeight = FontWeight.Bold) })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("شريط الأخبار", fontWeight = FontWeight.Bold) })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("الشعار والهوية", fontWeight = FontWeight.Bold) })
                    Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("وسائط PIP", fontWeight = FontWeight.Bold) })
                    Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("جدولة البث (${cfg.scheduleQueue.size})", fontWeight = FontWeight.Bold) })
                }

                when (selectedTab) {
                    0 -> {
                        CinemaCard(modifier = Modifier.fillMaxWidth()) {
                            Text("بيانات قناة الاستوديو ومصدر البث", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = cfg.studioTitle,
                                onValueChange = { cfg = cfg.copy(studioTitle = it); isDirty = true },
                                label = { Text("عنوان البث المباشر") },
                                colors = abotalalDarkFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = cfg.studioDescription,
                                onValueChange = { cfg = cfg.copy(studioDescription = it); isDirty = true },
                                label = { Text("وصف التغطية المباشرة") },
                                colors = abotalalDarkFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(10.dp))
                            Text("اختر مصدر البث:", style = MaterialTheme.typography.labelLarge, color = CrispWhite)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(
                                    "SCREEN" to "بث الشاشة",
                                    "URL" to "رابط مباشر",
                                    "LOCAL_VIDEO" to "فيديو محلي",
                                    "AUDIO" to "صوت / راديو"
                                ).forEach { (k, label) ->
                                    FilterChip(
                                        selected = cfg.activeSourceType == k,
                                        onClick = { cfg = cfg.copy(activeSourceType = k); isDirty = true },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))

                            when (cfg.activeSourceType) {
                                "SCREEN" -> {
                                    Text(
                                        "بث شاشة الهاتف مباشرة عبر MediaProjection كقناة MJPEG محلية فائقة السرعة:",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SoftSilver
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text("معدل الإطارات: ${cfg.screenFps} FPS", color = CrispWhite, style = MaterialTheme.typography.labelMedium)
                                    Slider(
                                        value = cfg.screenFps.toFloat(),
                                        onValueChange = { cfg = cfg.copy(screenFps = it.toInt()); isDirty = true },
                                        valueRange = 4f..20f
                                    )
                                    Text("جودة الصورة: ${cfg.screenQuality}%", color = CrispWhite, style = MaterialTheme.typography.labelMedium)
                                    Slider(
                                        value = cfg.screenQuality.toFloat(),
                                        onValueChange = { cfg = cfg.copy(screenQuality = it.toInt()); isDirty = true },
                                        valueRange = 40f..92f
                                    )
                                    Text("الدقة القصوى للعرض: ${cfg.screenMaxWidth}px", color = CrispWhite, style = MaterialTheme.typography.labelMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(640, 800, 960, 1280).forEach { w ->
                                            FilterChip(
                                                selected = cfg.screenMaxWidth == w,
                                                onClick = { cfg = cfg.copy(screenMaxWidth = w); isDirty = true },
                                                label = { Text("${w}px") }
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    if (!screenState.isCapturing) {
                                        Button(
                                            onClick = {
                                                val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                                screenCaptureLauncher.launch(mgr.createScreenCaptureIntent())
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("start_screen_capture_btn")
                                        ) {
                                            Icon(Icons.Default.ScreenShare, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("بدء بث الشاشة الآن", fontWeight = FontWeight.Black)
                                        }
                                    } else {
                                        Text(
                                            "جاري البث: ${screenState.frameCount} إطار • آخر إطار: ${formatBytes(screenState.frameSizeBytes.toLong())}",
                                            color = EmeraldSuccess,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onSetPaused(!screenState.isPaused) },
                                                colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(if (screenState.isPaused) "استئناف البث" else "إيقاف مؤقت", color = DeepNavyVoid, fontWeight = FontWeight.Bold)
                                            }
                                            Button(
                                                onClick = {
                                                    StreamingForegroundService.stopScreenProjection(context)
                                                    onStopScreenBroadcast()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("إنهاء بث الشاشة", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    screenState.lastError?.let {
                                        Spacer(Modifier.height(6.dp))
                                        Text(it, color = CinemaRedSoft, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                "URL" -> {
                                    OutlinedTextField(
                                        value = cfg.activeSourceUrl,
                                        onValueChange = { cfg = cfg.copy(activeSourceUrl = it); isDirty = true },
                                        label = { Text("رابط البث المباشر (m3u8 / mpd / mp4 / YouTube Live)") },
                                        colors = abotalalDarkFieldColors(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                "LOCAL_VIDEO" -> {
                                    OutlinedButton(
                                        onClick = { localVideoPicker.launch(arrayOf("video/*", "*/*")) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (cfg.activeSourceLocalPath.isBlank()) "اختيار ملف فيديو من الجهاز" else "✓ فيديو محدد: ${cfg.activeSourceLocalPath.substringAfterLast('/')}")
                                    }
                                }
                                "AUDIO" -> {
                                    OutlinedButton(
                                        onClick = { localAudioPicker.launch(arrayOf("audio/*", "*/*")) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (cfg.activeSourceLocalPath.isBlank()) "اختيار ملف صوتي للراديو المباشر" else "✓ صوت محدد: ${cfg.activeSourceLocalPath.substringAfterLast('/')}")
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = cfg.activeSourceUrl,
                                        onValueChange = { cfg = cfg.copy(activeSourceUrl = it); isDirty = true },
                                        label = { Text("أو رابط بث صوتي مباشر (اختياري)") },
                                        colors = abotalalDarkFieldColors(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("إظهار الطبقات (الشريط والشعار) للمشاهدين", color = CrispWhite, modifier = Modifier.weight(1f))
                                Switch(checked = cfg.showOverlaysOnStream, onCheckedChange = { cfg = cfg.copy(showOverlaysOnStream = it); isDirty = true })
                            }
                        }
                    }

                    1 -> {
                        CinemaCard(modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("شريط الأخبار المتحرك", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                                Switch(checked = cfg.tickerEnabled, onCheckedChange = { cfg = cfg.copy(tickerEnabled = it); isDirty = true })
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = cfg.tickerBadgeText,
                                onValueChange = { cfg = cfg.copy(tickerBadgeText = it); isDirty = true },
                                label = { Text("شارة الشريط (مثال: عاجل / مباشر)") },
                                colors = abotalalDarkFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newTickerText,
                                    onValueChange = { newTickerText = it },
                                    label = { Text("إضافة خبر جديد للشريط") },
                                    colors = abotalalDarkFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val clean = newTickerText.trim()
                                        if (clean.isNotBlank()) {
                                            cfg = cfg.copy(tickerItems = cfg.tickerItems + clean)
                                            newTickerText = ""
                                            isDirty = true
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalGold)
                                ) { Text("إضافة", color = DeepNavyVoid, fontWeight = FontWeight.Black) }
                            }
                            Spacer(Modifier.height(6.dp))
                            cfg.tickerItems.forEachIndexed { idx, item ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                ) {
                                    Text("• $item", color = CrispWhite, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                    IconButton(onClick = {
                                        cfg = cfg.copy(tickerItems = cfg.tickerItems.filterIndexed { i, _ -> i != idx })
                                        isDirty = true
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف الخبر", tint = CinemaRedSoft)
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = cfg.tickerBgColorHex,
                                    onValueChange = { cfg = cfg.copy(tickerBgColorHex = it); isDirty = true },
                                    label = { Text("لون الخلفية") },
                                    colors = abotalalDarkFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = cfg.tickerTextColorHex,
                                    onValueChange = { cfg = cfg.copy(tickerTextColorHex = it); isDirty = true },
                                    label = { Text("لون النص") },
                                    colors = abotalalDarkFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = cfg.tickerAccentColorHex,
                                    onValueChange = { cfg = cfg.copy(tickerAccentColorHex = it); isDirty = true },
                                    label = { Text("لون الشارة") },
                                    colors = abotalalDarkFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("سرعة الحركة: ${cfg.tickerSpeedPxPerSec} px/s", color = CrispWhite, style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = cfg.tickerSpeedPxPerSec.toFloat(),
                                onValueChange = { cfg = cfg.copy(tickerSpeedPxPerSec = it.toInt()); isDirty = true },
                                valueRange = 25f..180f
                            )
                            Text("حجم الخط: ${cfg.tickerFontSizeSp} sp", color = CrispWhite, style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = cfg.tickerFontSizeSp.toFloat(),
                                onValueChange = { cfg = cfg.copy(tickerFontSizeSp = it.toInt()); isDirty = true },
                                valueRange = 11f..22f
                            )
                            Text("الموضع والاتجاه والوزن:", color = SoftSilver, style = MaterialTheme.typography.labelSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("BOTTOM" to "أسفل", "TOP" to "أعلى", "FLOATING_BOTTOM" to "عائم بالأسفل").forEach { (k, label) ->
                                    FilterChip(
                                        selected = cfg.tickerPosition == k,
                                        onClick = {
                                            cfg = cfg.copy(tickerPosition = k, studioRevision = System.currentTimeMillis())
                                            isDirty = false
                                            onSaveOverlay(cfg)
                                        },
                                        label = { Text(label) }
                                    )
                                }
                                listOf("RTL" to "يمين ← يسار", "LTR" to "يسار → يمين").forEach { (k, label) ->
                                    FilterChip(
                                        selected = cfg.tickerDirection == k,
                                        onClick = {
                                            cfg = cfg.copy(tickerDirection = k, studioRevision = System.currentTimeMillis())
                                            isDirty = false
                                            onSaveOverlay(cfg)
                                        },
                                        label = { Text(label, fontWeight = FontWeight.Black) }
                                    )
                                }
                                listOf("NORMAL" to "عادي", "MEDIUM" to "متوسط", "BOLD" to "عريض").forEach { (k, label) ->
                                    FilterChip(
                                        selected = cfg.tickerFontWeight == k,
                                        onClick = {
                                            cfg = cfg.copy(tickerFontWeight = k, studioRevision = System.currentTimeMillis())
                                            isDirty = true
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        CinemaCard(modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("الشعار المتحرك (SVG / PNG / GIF / WebP)", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                                Switch(checked = cfg.logoEnabled, onCheckedChange = { cfg = cfg.copy(logoEnabled = it); isDirty = true })
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { logoPicker.launch(arrayOf("image/svg+xml", "image/*")) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (cfg.logoPath.isBlank()) "اختيار شعار (SVG / PNG / GIF / JPG / WebP)" else "✓ شعار محدد — اضغط للتغيير")
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("موضع الشعار:", color = SoftSilver, style = MaterialTheme.typography.labelSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "TOP_RIGHT" to "أعلى يمين",
                                    "TOP_LEFT" to "أعلى يسار",
                                    "BOTTOM_RIGHT" to "أسفل يمين",
                                    "BOTTOM_LEFT" to "أسفل يسار"
                                ).forEach { (k, l) ->
                                    FilterChip(selected = cfg.logoPosition == k, onClick = { cfg = cfg.copy(logoPosition = k); isDirty = true }, label = { Text(l) })
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("حجم الشعار: ${cfg.logoSizeDp} dp | الشفافية: ${(cfg.logoOpacity * 100).toInt()}%", color = CrispWhite, style = MaterialTheme.typography.labelMedium)
                            Slider(value = cfg.logoSizeDp.toFloat(), onValueChange = { cfg = cfg.copy(logoSizeDp = it.toInt()); isDirty = true }, valueRange = 32f..120f)
                            Slider(value = cfg.logoOpacity, onValueChange = { cfg = cfg.copy(logoOpacity = it); isDirty = true }, valueRange = 0.2f..1f)
                            Text("انحناء الحواف: ${cfg.logoCornerRadiusDp} dp", color = CrispWhite, style = MaterialTheme.typography.labelMedium)
                            Slider(value = cfg.logoCornerRadiusDp.toFloat(), onValueChange = { cfg = cfg.copy(logoCornerRadiusDp = it.toInt()); isDirty = true }, valueRange = 0f..48f)
                            Text("حركة الشعار:", color = SoftSilver, style = MaterialTheme.typography.labelSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "NONE" to "ثابت",
                                    "PULSE" to "نبض",
                                    "FLOAT" to "طفو",
                                    "ROTATE_SLOW" to "دوران",
                                    "SHIMMER" to "بريق",
                                    "BOUNCE" to "ارتداد",
                                    "FADE_IN_OUT" to "تلاشي"
                                ).forEach { (k, l) ->
                                    FilterChip(selected = cfg.logoAnimation == k, onClick = { cfg = cfg.copy(logoAnimation = k); isDirty = true }, label = { Text(l) })
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = SubtleBorder)
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("شريط العنوان السفلي (Lower Third)", style = MaterialTheme.typography.titleSmall, color = RoyalGold)
                                Switch(checked = cfg.lowerThirdEnabled, onCheckedChange = { cfg = cfg.copy(lowerThirdEnabled = it); isDirty = true })
                            }
                            OutlinedTextField(
                                value = cfg.lowerThirdTitle,
                                onValueChange = { cfg = cfg.copy(lowerThirdTitle = it); isDirty = true },
                                label = { Text("العنوان الرئيسي") },
                                colors = abotalalDarkFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = cfg.lowerThirdSubtitle,
                                onValueChange = { cfg = cfg.copy(lowerThirdSubtitle = it); isDirty = true },
                                label = { Text("العنوان الفرعي") },
                                colors = abotalalDarkFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    3 -> {
                        CinemaCard(modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("طبقة وسائط متراكبة (PIP Overlay)", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                                Switch(checked = cfg.overlayMediaEnabled, onCheckedChange = { cfg = cfg.copy(overlayMediaEnabled = it); isDirty = true })
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { pipMediaPicker.launch(arrayOf("image/*", "video/*", "audio/*")) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (cfg.overlayMediaPath.isBlank()) "اختيار صورة / فيديو / صوت فوق البث" else "✓ ملف محدد (${cfg.overlayMediaType})")
                            }
                            if (cfg.overlayMediaPath.isNotBlank()) {
                                TextButton(onClick = {
                                    cfg = cfg.copy(overlayMediaPath = "", overlayMediaType = "NONE", overlayMediaEnabled = false)
                                    isDirty = true
                                }) { Text("إزالة الوسائط المتراكبة", color = CinemaRedSoft) }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("حجم نافذة PIP: ${cfg.overlayMediaSizeDp} dp", color = CrispWhite, style = MaterialTheme.typography.labelMedium)
                            Slider(value = cfg.overlayMediaSizeDp.toFloat(), onValueChange = { cfg = cfg.copy(overlayMediaSizeDp = it.toInt()); isDirty = true }, valueRange = 64f..220f)
                            Text("مستوى الصوت: ${(cfg.overlayMediaVolume * 100).toInt()}%", color = CrispWhite, style = MaterialTheme.typography.labelMedium)
                            Slider(value = cfg.overlayMediaVolume, onValueChange = { cfg = cfg.copy(overlayMediaVolume = it); isDirty = true }, valueRange = 0f..1f)
                            Text("الموضع:", color = SoftSilver, style = MaterialTheme.typography.labelSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "TOP_RIGHT" to "أعلى يمين",
                                    "TOP_LEFT" to "أعلى يسار",
                                    "BOTTOM_RIGHT" to "أسفل يمين",
                                    "BOTTOM_LEFT" to "أسفل يسار"
                                ).forEach { (k, l) ->
                                    FilterChip(selected = cfg.overlayMediaPosition == k, onClick = { cfg = cfg.copy(overlayMediaPosition = k); isDirty = true }, label = { Text(l) })
                                }
                            }
                        }
                    }

                    4 -> {
                        CinemaCard(modifier = Modifier.fillMaxWidth()) {
                            Text("جدولة وترتيب محتوى البث المباشر", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "أضف عدة مقاطع فيديو أو أفلام أو قنوات أو روابط ورتبها لتعمل بالتتابع داخل البث المباشر للاستوديو.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSilver
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("الانتقال التلقائي للعنصر التالي", color = CrispWhite, style = MaterialTheme.typography.bodySmall)
                                Switch(checked = cfg.scheduleAutoAdvance, onCheckedChange = { cfg = cfg.copy(scheduleAutoAdvance = it); isDirty = true })
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("إعادة تكرار الجدول باستمرار", color = CrispWhite, style = MaterialTheme.typography.bodySmall)
                                Switch(checked = cfg.scheduleLoopEnabled, onCheckedChange = { cfg = cfg.copy(scheduleLoopEnabled = it); isDirty = true })
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { showContentPickerDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("من مكتبة الاستراحة")
                                }
                                OutlinedButton(
                                    onClick = { scheduleVideoPicker.launch(arrayOf("video/*", "*/*")) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("فيديو من الجهاز")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = newScheduleTitle,
                                onValueChange = { newScheduleTitle = it },
                                label = { Text("عنوان فقرة / رابط مخصص") },
                                singleLine = true,
                                colors = abotalalDarkFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newScheduleUrl,
                                    onValueChange = { newScheduleUrl = it },
                                    label = { Text("رابط البث (m3u8 / mp4 / YouTube)") },
                                    singleLine = true,
                                    colors = abotalalDarkFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        if (newScheduleUrl.isNotBlank()) {
                                            val item = StudioScheduleItem(
                                                id = UUID.randomUUID().toString(),
                                                title = newScheduleTitle.trim().ifBlank { "فقرة بث ${cfg.scheduleQueue.size + 1}" },
                                                sourceType = "URL",
                                                sourceUrl = newScheduleUrl.trim(),
                                                enabled = true
                                            )
                                            cfg = cfg.copy(scheduleQueue = cfg.scheduleQueue + item)
                                            newScheduleTitle = ""
                                            newScheduleUrl = ""
                                            isDirty = true
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalGold)
                                ) { Text("إضافة", color = DeepNavyVoid, fontWeight = FontWeight.Black) }
                            }

                            if (cfg.scheduleQueue.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = {
                                            val prev = if (cfg.activeScheduleIndex <= 0) cfg.scheduleQueue.lastIndex else cfg.activeScheduleIndex - 1
                                            cfg = cfg.copy(activeScheduleIndex = prev, isLiveOnAir = true, studioRevision = System.currentTimeMillis())
                                            isDirty = false
                                            onSaveOverlay(cfg)
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("السابق", color = CrispWhite) }
                                    Button(
                                        onClick = {
                                            val next = if (cfg.activeScheduleIndex < 0 || cfg.activeScheduleIndex >= cfg.scheduleQueue.lastIndex) 0 else cfg.activeScheduleIndex + 1
                                            cfg = cfg.copy(activeScheduleIndex = next, isLiveOnAir = true, studioRevision = System.currentTimeMillis())
                                            isDirty = false
                                            onSaveOverlay(cfg)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("تشغيل التالي", fontWeight = FontWeight.Black) }
                                }
                                Spacer(Modifier.height(8.dp))
                                cfg.scheduleQueue.forEachIndexed { idx, item ->
                                    val isActiveItem = idx == cfg.activeScheduleIndex
                                    Surface(
                                        color = if (isActiveItem) RoyalBlue.copy(alpha = 0.3f) else DeepNavyElevated,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, if (isActiveItem) CinemaRed else SubtleBorder),
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text("${idx + 1}.", color = RoyalGoldBright, fontWeight = FontWeight.Black)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(item.title, color = CrispWhite, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "${item.sourceType}${if (isActiveItem) " • يُبث الآن" else ""}",
                                                    color = if (isActiveItem) EmeraldBright else SoftSilver,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                            IconButton(onClick = {
                                                cfg = cfg.copy(activeScheduleIndex = idx, isLiveOnAir = true, studioRevision = System.currentTimeMillis())
                                                isDirty = false
                                                onSaveOverlay(cfg)
                                            }) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = "بث الآن", tint = EmeraldBright)
                                            }
                                            IconButton(
                                                enabled = idx > 0,
                                                onClick = {
                                                    val m = cfg.scheduleQueue.toMutableList()
                                                    val tmp = m[idx - 1]; m[idx - 1] = m[idx]; m[idx] = tmp
                                                    cfg = cfg.copy(scheduleQueue = m); isDirty = true
                                                }
                                            ) { Icon(Icons.Default.ArrowUpward, contentDescription = "رفع", tint = CrispWhite) }
                                            IconButton(
                                                enabled = idx < cfg.scheduleQueue.lastIndex,
                                                onClick = {
                                                    val m = cfg.scheduleQueue.toMutableList()
                                                    val tmp = m[idx + 1]; m[idx + 1] = m[idx]; m[idx] = tmp
                                                    cfg = cfg.copy(scheduleQueue = m); isDirty = true
                                                }
                                            ) { Icon(Icons.Default.ArrowDownward, contentDescription = "خفض", tint = CrispWhite) }
                                            IconButton(onClick = {
                                                val updatedList = cfg.scheduleQueue.filterIndexed { i, _ -> i != idx }
                                                val newIdx = if (cfg.activeScheduleIndex >= updatedList.size) -1 else cfg.activeScheduleIndex
                                                cfg = cfg.copy(scheduleQueue = updatedList, activeScheduleIndex = newIdx)
                                                isDirty = true
                                            }) { Icon(Icons.Default.Delete, contentDescription = "حذف", tint = CinemaRedSoft) }
                                        }
                                    }
                                }
                            } else {
                                Spacer(Modifier.height(10.dp))
                                Text("لا توجد فقرات مجدولة بعد — أضف فيلماً أو قناة أو فيديو من الأعلى.", color = MutedSlate, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showContentPickerDialog) {
        AlertDialog(
            onDismissRequest = { showContentPickerDialog = false },
            containerColor = DeepNavyCard,
            titleContentColor = RoyalGold,
            textContentColor = SoftSilver,
            title = { Text("اختر محتوى لإضافته لجدول البث") },
            text = {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (availableMovies.isNotEmpty()) {
                        Text("الأفلام (${availableMovies.size})", color = RoyalGoldBright, fontWeight = FontWeight.Bold)
                        availableMovies.take(25).forEach { mov ->
                            TextButton(
                                onClick = {
                                    val srcType = if (mov.videoPath.isNotBlank()) "LOCAL_VIDEO" else "URL"
                                    val item = StudioScheduleItem(
                                        id = UUID.randomUUID().toString(),
                                        title = mov.title,
                                        sourceType = srcType,
                                        sourceUrl = mov.videoUrl,
                                        localPath = mov.videoPath,
                                        enabled = true
                                    )
                                    cfg = cfg.copy(scheduleQueue = cfg.scheduleQueue + item)
                                    isDirty = true
                                    showContentPickerDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("🎬 ${mov.title}", color = CrispWhite, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                    if (availableChannels.isNotEmpty()) {
                        Text("قنوات البث المباشر (${availableChannels.size})", color = EmeraldBright, fontWeight = FontWeight.Bold)
                        availableChannels.filter { it.id != cfg.studioChannelId }.take(25).forEach { ch ->
                            TextButton(
                                onClick = {
                                    val item = StudioScheduleItem(
                                        id = UUID.randomUUID().toString(),
                                        title = ch.name,
                                        sourceType = "URL",
                                        sourceUrl = ch.streamUrl,
                                        enabled = true
                                    )
                                    cfg = cfg.copy(scheduleQueue = cfg.scheduleQueue + item)
                                    isDirty = true
                                    showContentPickerDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("📡 ${ch.name}", color = CrispWhite, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                    if (availableMovies.isEmpty() && availableChannels.isEmpty()) {
                        Text("لا توجد أفلام أو قنوات مضافة بعد — يمكنك إضافة فيديو من الجهاز أو رابط مباشر.", color = MutedSlate)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showContentPickerDialog = false }) { Text("إغلاق") }
            }
        )
    }
}

@Composable
private fun StudioLivePreviewCanvas(
    cfg: LiveStudioOverlayConfig,
    screenState: ScreenBroadcastState,
    latestScreenFrame: ByteArray?,
    resolveLocalFile: (String) -> File?
) {
    val frameBitmap = remember(latestScreenFrame) {
        latestScreenFrame?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }
    val infinite = rememberInfiniteTransition(label = "studio_preview_anim")
    val pulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse"
    )
    val rotate by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing)),
        label = "rotate"
    )
    val floatY by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "float"
    )
    val fade by infinite.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300), RepeatMode.Reverse),
        label = "fade"
    )

    val logoModifier = Modifier
        .size(cfg.logoSizeDp.coerceIn(32, 92).dp)
        .alpha(if (cfg.logoAnimation == "FADE_IN_OUT") fade * cfg.logoOpacity else cfg.logoOpacity)
        .let { m ->
            when (cfg.logoAnimation) {
                "PULSE" -> m.scale(pulse)
                "ROTATE_SLOW" -> m.rotate(rotate)
                "FLOAT", "BOUNCE" -> m.offset(y = floatY.dp)
                else -> m
            }
        }
        .clip(RoundedCornerShape(cfg.logoCornerRadiusDp.dp))

    val logoAlignment = when (cfg.logoPosition) {
        "TOP_LEFT" -> Alignment.TopStart
        "BOTTOM_RIGHT" -> Alignment.BottomEnd
        "BOTTOM_LEFT" -> Alignment.BottomStart
        else -> Alignment.TopEnd
    }
    val pipAlignment = when (cfg.overlayMediaPosition) {
        "TOP_LEFT" -> Alignment.TopStart
        "BOTTOM_RIGHT" -> Alignment.BottomEnd
        "BOTTOM_LEFT" -> Alignment.BottomStart
        else -> Alignment.TopEnd
    }

    val tickerBg = remember(cfg.tickerBgColorHex) { parseSafeHexColor(cfg.tickerBgColorHex, Color(0xFF0A1B4D)) }
    val tickerFg = remember(cfg.tickerTextColorHex) { parseSafeHexColor(cfg.tickerTextColorHex, Color.White) }
    val tickerAccent = remember(cfg.tickerAccentColorHex) { parseSafeHexColor(cfg.tickerAccentColorHex, Color(0xFFDC2626)) }
    val tickerFontWeight = when (cfg.tickerFontWeight) {
        "NORMAL" -> FontWeight.Normal
        "MEDIUM" -> FontWeight.Medium
        else -> FontWeight.Bold
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(DeepNavyVoid, RoyalBlueDeep, Color(0xFF020617))))
            .border(1.5.dp, if (cfg.isLiveOnAir || screenState.isCapturing) CinemaRed else RoyalGold.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
    ) {
        if (frameBitmap != null && cfg.activeSourceType == "SCREEN") {
            Image(
                bitmap = frameBitmap,
                contentDescription = "معاينة بث الشاشة",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = when (cfg.activeSourceType) {
                        "SCREEN" -> Icons.Default.ScreenShare
                        "AUDIO" -> Icons.Default.Radio
                        "LOCAL_VIDEO" -> Icons.Default.VideoFile
                        else -> Icons.Default.LiveTv
                    },
                    contentDescription = null,
                    tint = RoyalGoldBright,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = cfg.studioTitle.ifBlank { "ABOTALAL TV STUDIO" },
                    color = CrispWhite,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (screenState.isCapturing) "بث الشاشة نشط..." else "معاينة الاستوديو المباشرة (${cfg.activeSourceType})",
                    color = SoftSilver,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        if (cfg.showOverlaysOnStream) {
            if (cfg.logoEnabled) {
                Box(modifier = Modifier.align(logoAlignment).padding(10.dp)) {
                    if (cfg.logoPath.isNotBlank()) {
                        ContentPosterImage(
                            relativePath = cfg.logoPath,
                            contentDescription = "شعار الاستوديو",
                            resolveLocalFile = resolveLocalFile,
                            contentScale = ContentScale.Fit,
                            cornerRadius = cfg.logoCornerRadiusDp.dp,
                            modifier = logoModifier
                        )
                    } else {
                        Surface(
                            color = RoyalBlue.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(cfg.logoCornerRadiusDp.dp),
                            modifier = logoModifier
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("AT", color = CrispWhite, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }

            if (cfg.overlayMediaEnabled && cfg.overlayMediaPath.isNotBlank()) {
                ContentPosterImage(
                    relativePath = cfg.overlayMediaPath,
                    contentDescription = "طبقة PIP",
                    resolveLocalFile = resolveLocalFile,
                    modifier = Modifier
                        .align(pipAlignment)
                        .padding(10.dp)
                        .size(width = (cfg.overlayMediaSizeDp * 0.6f).dp, height = (cfg.overlayMediaSizeDp * 0.36f).dp)
                        .border(1.dp, RoyalGold, RoundedCornerShape(8.dp))
                )
            }

            if (cfg.lowerThirdEnabled) {
                Surface(
                    color = DeepNavyVoid.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, tickerAccent),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 10.dp, bottom = if (cfg.tickerEnabled && cfg.tickerPosition != "TOP") 40.dp else 10.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                        Text(cfg.lowerThirdTitle, color = CrispWhite, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1)
                        if (cfg.lowerThirdSubtitle.isNotBlank()) {
                            Text(cfg.lowerThirdSubtitle, color = RoyalGoldBright, fontSize = 9.sp, maxLines = 1)
                        }
                    }
                }
            }

            if (cfg.tickerEnabled && cfg.tickerItems.isNotEmpty()) {
                val tickerAlign = if (cfg.tickerPosition == "TOP") Alignment.TopCenter else Alignment.BottomCenter
                val pad = if (cfg.tickerPosition == "FLOATING_BOTTOM") PaddingValues(horizontal = 10.dp, vertical = 8.dp) else PaddingValues(0.dp)
                val joined = remember(cfg.tickerItems) { cfg.tickerItems.joinToString("   ✦   ") }
                var containerWidthPx by remember { mutableFloatStateOf(300f) }
                var textWidthPx by remember { mutableFloatStateOf(200f) }
                var offsetPx by remember(joined, cfg.tickerDirection, cfg.tickerSpeedPxPerSec, cfg.studioRevision) {
                    mutableFloatStateOf(if (cfg.tickerDirection == "LTR") -220f else 320f)
                }
                val speed = cfg.tickerSpeedPxPerSec.coerceIn(20, 220)
                LaunchedEffect(joined, cfg.tickerDirection, speed, containerWidthPx, textWidthPx) {
                    offsetPx = if (cfg.tickerDirection == "LTR") -textWidthPx else containerWidthPx
                    while (isActive) {
                        delay(20L)
                        val delta = speed * 0.020f
                        if (cfg.tickerDirection == "LTR") {
                            // يسار → يمين
                            offsetPx += delta
                            if (offsetPx > containerWidthPx + 24f) offsetPx = -textWidthPx
                        } else {
                            // يمين ← يسار (العربي الطبيعي)
                            offsetPx -= delta
                            if (offsetPx < -textWidthPx - 24f) offsetPx = containerWidthPx
                        }
                    }
                }
                Surface(
                    color = tickerBg.copy(alpha = 0.94f),
                    shape = if (cfg.tickerPosition == "FLOATING_BOTTOM") RoundedCornerShape(999.dp) else RoundedCornerShape(0.dp),
                    modifier = Modifier.align(tickerAlign).padding(pad).fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (cfg.tickerBadgeText.isNotBlank()) {
                            Surface(color = tickerAccent) {
                                Text(
                                    text = cfg.tickerBadgeText,
                                    color = CrispWhite,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(0.dp))
                                .onSizeChanged { containerWidthPx = it.width.toFloat().coerceAtLeast(100f) }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = joined,
                                color = tickerFg,
                                fontSize = (cfg.tickerFontSizeSp - 2).coerceIn(9, 16).sp,
                                fontWeight = tickerFontWeight,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .onSizeChanged { textWidthPx = it.width.toFloat().coerceAtLeast(80f) }
                                    .offset { IntOffset(offsetPx.roundToInt(), 0) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parseSafeHexColor(hex: String, fallback: Color): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex.trim()))
    }.getOrDefault(fallback)
}
