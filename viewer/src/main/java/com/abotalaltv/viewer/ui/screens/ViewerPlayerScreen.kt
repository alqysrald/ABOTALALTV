package com.abotalaltv.viewer.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.abotalaltv.viewer.model.PlayableItem
import com.abotalaltv.viewer.theme.*
import com.abotalaltv.viewer.ui.components.ViewerPillBadge
import com.abotalaltv.viewer.ui.components.ViewerTopWaveHeader
import com.abotalaltv.viewer.ui.components.formatSecondsLabel
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun ViewerPlayerScreen(
    item: PlayableItem,
    onProgressReport: (positionSec: Long, durationSec: Long, elapsedDeltaSec: Long, state: String) -> Unit,
    onPlayNext: (PlayableItem) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val activity = remember(context) { context.findViewerActivity() }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val isYoutube = remember(item.streamUrl, item.sourceType) {
        item.sourceType.equals("YOUTUBE", true) || isYoutubeUrl(item.streamUrl)
    }
    val youtubeId = remember(item.streamUrl) { if (isYoutube) extractYoutubeVideoId(item.streamUrl) else null }

    var isFullscreen by remember { mutableStateOf(false) }
    var isPortraitVideo by remember { mutableStateOf(false) }

    DisposableEffect(isFullscreen, isPortraitVideo) {
        activity?.requestedOrientation = when {
            isPortraitVideo -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            isFullscreen -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    if (isYoutube) {
        ViewerYoutubePlayer(
            title = item.title,
            originalUrl = item.streamUrl,
            videoId = youtubeId,
            isFullscreen = isFullscreen,
            onToggleFullscreen = { isFullscreen = !isFullscreen },
            onBack = onBack
        )
        return
    }

    var errorText by remember(item.streamUrl) { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var bufferedPct by remember { mutableIntStateOf(0) }
    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSettingsPanel by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var subtitlesEnabled by remember { mutableStateOf(item.subtitleUrl.isNotBlank()) }
    var brightnessFraction by remember { mutableFloatStateOf(0.8f) }

    val exoPlayer = remember(item.streamUrl, item.subtitleUrl) {
        ExoPlayer.Builder(context).build().apply {
            val uri = Uri.parse(item.streamUrl.trim())
            val builder = MediaItem.Builder().setUri(uri)
            val low = item.streamUrl.lowercase()
            when {
                low.contains(".m3u8") -> builder.setMimeType(MimeTypes.APPLICATION_M3U8)
                low.contains(".mpd") -> builder.setMimeType(MimeTypes.APPLICATION_MPD)
            }
            if (item.subtitleUrl.isNotBlank()) {
                builder.setSubtitleConfigurations(
                    listOf(
                        MediaItem.SubtitleConfiguration.Builder(Uri.parse(item.subtitleUrl))
                            .setMimeType(MimeTypes.TEXT_VTT)
                            .setLanguage("ar")
                            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                            .build()
                    )
                )
            }
            setMediaItem(builder.build())
            prepare()
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        val portrait = videoSize.height > videoSize.width
                        isPortraitVideo = portrait
                        if (!portrait) {
                            isFullscreen = true
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    errorText = "تعذر تشغيل المحتوى: ${error.localizedMessage ?: error.errorCodeName}"
                }
            })
        }
    }

    LaunchedEffect(exoPlayer) {
        var reportTick = 0
        while (true) {
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            bufferedPct = exoPlayer.bufferedPercentage
            reportTick++
            if (reportTick >= 20) {
                reportTick = 0
                onProgressReport(
                    positionMs / 1000L,
                    durationMs / 1000L,
                    if (exoPlayer.isPlaying) 8L else 0L,
                    if (exoPlayer.isPlaying) "WATCHING" else "PAUSED"
                )
            }
            delay(400L)
        }
    }

    LaunchedEffect(showControls, isPlaying, isLocked) {
        if (showControls && isPlaying && !isLocked) {
            delay(4500L)
            showControls = false
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            onProgressReport(
                exoPlayer.currentPosition.coerceAtLeast(0L) / 1000L,
                exoPlayer.duration.coerceAtLeast(0L) / 1000L,
                2L,
                "BROWSING"
            )
            exoPlayer.release()
        }
    }

    val detectedFormat = remember(item.sourceType, item.streamUrl) {
        when {
            item.isAudio -> "AUDIO"
            item.streamUrl.contains(".m3u8", true) -> "HLS"
            item.streamUrl.contains(".mpd", true) -> "DASH"
            item.streamUrl.startsWith("rtsp://", true) -> "RTSP"
            else -> item.sourceType.ifBlank { "HD STREAM" }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { showControls = !showControls }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    this.resizeMode = resizeMode
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view -> view.resizeMode = resizeMode },
            modifier = Modifier.fillMaxSize()
        )

        if (item.isAudio) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = RoyalBlueDeep.copy(alpha = 0.85f),
                    border = BorderStroke(2.dp, RoyalGoldBright),
                    modifier = Modifier.size(110.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(56.dp))
                    }
                }
                Text(item.title, color = CrispWhite, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            }
        }

        if (errorText != null) {
            Surface(
                color = CinemaRedDeep.copy(alpha = 0.92f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.align(Alignment.Center).padding(24.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CrispWhite, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(errorText!!, color = CrispWhite, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            errorText = null
                            exoPlayer.prepare()
                            exoPlayer.play()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                    ) { Text("إعادة المحاولة") }
                }
            }
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent, Color.Black.copy(alpha = 0.9f))
                        )
                    )
            ) {
                if (isLocked) {
                    Surface(
                        onClick = { isLocked = false },
                        shape = RoundedCornerShape(999.dp),
                        color = RoyalBlue.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, CrispWhite),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(16.dp)
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LockOpen, contentDescription = "فتح القفل", tint = CrispWhite)
                            Spacer(Modifier.width(6.dp))
                            Text("فتح القفل", color = CrispWhite, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onBack,
                            shape = CircleShape,
                            color = RoyalBlue.copy(alpha = 0.78f),
                            modifier = Modifier.size(44.dp).testTag("viewer_player_back_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = CrispWhite)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = CrispWhite,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ViewerPillBadge(detectedFormat, RoyalBlue)
                                ViewerPillBadge("${playbackSpeed}x", CinemaRed)
                                ViewerPillBadge(if (isPortraitVideo) "عمودي تلقائي" else "أفقي تلقائي", DeepNavyElevated)
                            }
                        }
                        IconButton(onClick = { isLocked = true }) {
                            Icon(Icons.Default.Lock, contentDescription = "قفل الشاشة", tint = CrispWhite)
                        }
                        IconButton(onClick = { showSettingsPanel = !showSettingsPanel }) {
                            Icon(Icons.Default.Tune, contentDescription = "خيارات الصوت والسطوع", tint = RoyalGoldBright)
                        }
                        IconButton(onClick = { isFullscreen = !isFullscreen }) {
                            Icon(
                                if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = "تبديل الاتجاه",
                                tint = CrispWhite
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(26.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                            shape = CircleShape,
                            color = DeepNavyCard.copy(alpha = 0.75f),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Replay10, contentDescription = "تأخير 10 ثوان", tint = CrispWhite, modifier = Modifier.size(30.dp))
                            }
                        }

                        Surface(
                            onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                            shape = CircleShape,
                            color = CinemaRed,
                            border = BorderStroke(2.dp, CrispWhite),
                            shadowElevation = 10.dp,
                            modifier = Modifier.size(72.dp).testTag("viewer_player_play_pause")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                                    tint = CrispWhite,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                val target = exoPlayer.currentPosition + 10_000L
                                exoPlayer.seekTo(if (durationMs > 0) target.coerceAtMost(durationMs) else target)
                            },
                            shape = CircleShape,
                            color = DeepNavyCard.copy(alpha = 0.75f),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Forward10, contentDescription = "تقديم 10 ثوان", tint = CrispWhite, modifier = Modifier.size(30.dp))
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        if (durationMs > 0L) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(formatSecondsLabel(positionMs / 1000L), style = MaterialTheme.typography.labelSmall, color = CrispWhite)
                                Slider(
                                    value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                                    onValueChange = { exoPlayer.seekTo(it.toLong()) },
                                    valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                                    colors = SliderDefaults.colors(
                                        thumbColor = CinemaRed,
                                        activeTrackColor = CinemaRed,
                                        inactiveTrackColor = CrispWhite.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                                )
                                Text(formatSecondsLabel(durationMs / 1000L), style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                            }
                        } else {
                            Text(
                                text = "بث مباشر / تشغيل مستمر • التخزين المؤقت $bufferedPct%",
                                style = MaterialTheme.typography.labelSmall,
                                color = RoyalGoldBright
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ViewerPlayerChip("السرعة ${playbackSpeed}x", Icons.Default.Speed) { showSpeedSheet = true }
                            ViewerPlayerChip(
                                when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_FILL -> "ملء الشاشة"
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "تكبير"
                                    else -> "ملائم"
                                },
                                Icons.Default.AspectRatio
                            ) {
                                resizeMode = when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                }
                            }
                            ViewerPlayerChip(
                                if (isMuted) "مكتوم" else "الصوت",
                                if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp
                            ) {
                                isMuted = !isMuted
                                exoPlayer.volume = if (isMuted) 0f else 1f
                            }
                            if (item.subtitleUrl.isNotBlank()) {
                                ViewerPlayerChip(
                                    if (subtitlesEnabled) "الترجمة ✓" else "الترجمة ✕",
                                    Icons.Default.Subtitles
                                ) {
                                    subtitlesEnabled = !subtitlesEnabled
                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled)
                                        .build()
                                }
                            }
                            if (item.nextEpisode != null) {
                                ViewerPlayerChip("الحلقة التالية", Icons.Default.SkipNext) {
                                    onPlayNext(item.nextEpisode)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showSettingsPanel && !isLocked) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = DeepNavyCard.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, RoyalBlueBright),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 66.dp, end = 16.dp)
                    .width(260.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("تحكم الصوت والسطوع", style = MaterialTheme.typography.titleSmall, color = RoyalGoldBright)
                        IconButton(onClick = { showSettingsPanel = false }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = CrispWhite)
                        }
                    }
                    Text("السطوع (${(brightnessFraction * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                    Slider(
                        value = brightnessFraction,
                        onValueChange = { v ->
                            brightnessFraction = v
                            activity?.window?.attributes = activity?.window?.attributes?.apply {
                                screenBrightness = v.coerceIn(0.05f, 1.0f)
                            }
                        }
                    )
                    val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15
                    var curVol by remember { mutableFloatStateOf((audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 8).toFloat()) }
                    Text("مستوى صوت الجهاز", style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                    Slider(
                        value = curVol,
                        valueRange = 0f..maxVol.toFloat(),
                        onValueChange = { v ->
                            curVol = v
                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, v.toInt(), 0)
                        }
                    )
                }
            }
        }
    }

    if (showSpeedSheet) {
        AlertDialog(
            onDismissRequest = { showSpeedSheet = false },
            containerColor = DeepNavyCard,
            titleContentColor = CrispWhite,
            textContentColor = SoftSilver,
            title = { Text("سرعة التشغيل") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                        Button(
                            onClick = {
                                playbackSpeed = sp
                                exoPlayer.playbackParameters = PlaybackParameters(sp)
                                showSpeedSheet = false
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (playbackSpeed == sp) CinemaRed else DeepNavyElevated
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("${sp}x") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedSheet = false }) { Text("إغلاق") }
            }
        )
    }
}

@Composable
private fun ViewerYoutubePlayer(
    title: String,
    originalUrl: String,
    videoId: String?,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val embedUrl = remember(videoId, originalUrl) {
        if (!videoId.isNullOrBlank()) "https://www.youtube-nocookie.com/embed/$videoId?autoplay=1&rel=0&playsinline=1"
        else originalUrl
    }
    Column(modifier = Modifier.fillMaxSize().background(DeepNavyVoid).navigationBarsPadding()) {
        if (!isFullscreen) {
            ViewerTopWaveHeader(
                title = title,
                subtitle = "مشغل YouTube المدمج",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onToggleFullscreen) {
                        Icon(Icons.Default.Fullscreen, contentDescription = "ملء الشاشة", tint = CrispWhite)
                    }
                    IconButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(originalUrl))) }
                    }) {
                        Icon(Icons.Default.OpenInNew, contentDescription = "فتح خارجياً", tint = RoyalGoldBright)
                    }
                }
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().background(Color.Black).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = CrispWhite) }
                Text(title, color = CrispWhite, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                IconButton(onClick = onToggleFullscreen) { Icon(Icons.Default.FullscreenExit, contentDescription = "تصغير", tint = CrispWhite) }
            }
        }
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    webChromeClient = WebChromeClient()
                    webViewClient = WebViewClient()
                    loadUrl(embedUrl)
                }
            },
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
    }
}

@Composable
private fun ViewerPlayerChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = DeepNavyElevated.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, RoyalBlueBright.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = RoyalGoldBright, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = CrispWhite, fontWeight = FontWeight.Bold)
        }
    }
}

private fun isYoutubeUrl(url: String): Boolean {
    val low = url.lowercase()
    return low.contains("youtube.com") || low.contains("youtu.be")
}

private fun extractYoutubeVideoId(url: String): String? {
    val clean = url.trim()
    val patterns = listOf(
        Regex("v=([a-zA-Z0-9_-]{11})"),
        Regex("youtu\\.be/([a-zA-Z0-9_-]{11})"),
        Regex("embed/([a-zA-Z0-9_-]{11})"),
        Regex("shorts/([a-zA-Z0-9_-]{11})")
    )
    for (p in patterns) {
        val m = p.find(clean)
        if (m != null) return m.groupValues[1]
    }
    return null
}

private tailrec fun Context.findViewerActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findViewerActivity()
    else -> null
}
