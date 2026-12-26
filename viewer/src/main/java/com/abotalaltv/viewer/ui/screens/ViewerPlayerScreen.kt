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
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.abotalaltv.viewer.model.PlayableItem
import com.abotalaltv.viewer.theme.*
import com.abotalaltv.viewer.ui.components.ViewerPillBadge
import com.abotalaltv.viewer.ui.components.ViewerTopWaveHeader
import com.abotalaltv.viewer.ui.components.formatSecondsLabel
import kotlinx.coroutines.delay

import android.graphics.BitmapFactory
import android.view.View
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.widget.FrameLayout
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.abotalaltv.viewer.model.LiveStudioOverlayConfig
import com.abotalaltv.viewer.network.LoungeApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

@OptIn(UnstableApi::class)
@Composable
fun ViewerPlayerScreen(
    item: PlayableItem,
    baseUrl: String = "",
    sessionToken: String = "",
    studioOverlay: LiveStudioOverlayConfig = LiveStudioOverlayConfig(),
    showDownloadButton: Boolean = false,
    onDownloadClick: (() -> Unit)? = null,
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

    val isStudioMjpeg = remember(item.sourceType, item.streamUrl) {
        item.sourceType.equals("STUDIO_MJPEG", true) || item.streamUrl.contains("/live/studio/screen.mjpg")
    }

    if (isStudioMjpeg) {
        ViewerStudioMjpegPlayer(
            title = item.title,
            streamUrl = item.streamUrl,
            baseUrl = baseUrl,
            sessionToken = sessionToken,
            overlay = studioOverlay,
            onBack = onBack
        )
        return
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
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) ABOTALAL-TV/2.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(25_000)
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
            val uri = Uri.parse(item.streamUrl.trim())
            val builder = MediaItem.Builder().setUri(uri)
            val low = item.streamUrl.lowercase()
            when {
                low.contains(".m3u8") -> builder.setMimeType(MimeTypes.APPLICATION_M3U8)
                low.contains(".mpd") -> builder.setMimeType(MimeTypes.APPLICATION_MPD)
                item.sourceType.equals("HLS", true) -> builder.setMimeType(MimeTypes.APPLICATION_M3U8)
                item.sourceType.equals("DASH", true) -> builder.setMimeType(MimeTypes.APPLICATION_MPD)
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
                        if (showDownloadButton && onDownloadClick != null) {
                            IconButton(
                                onClick = onDownloadClick,
                                modifier = Modifier.testTag("viewer_player_download_btn")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = "تحميل سريع", tint = RoyalGoldBright)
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

        if (item.showStudioOverlay && studioOverlay.showOverlaysOnStream) {
            LiveStudioOverlayCanvas(
                overlay = studioOverlay,
                baseUrl = baseUrl,
                sessionToken = sessionToken,
                modifier = Modifier.fillMaxSize()
            )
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
private fun ViewerStudioMjpegPlayer(
    title: String,
    streamUrl: String,
    baseUrl: String,
    sessionToken: String,
    overlay: LiveStudioOverlayConfig,
    onBack: () -> Unit
) {
    var currentFrame by remember { mutableStateOf<ImageBitmap?>(null) }
    var statusText by remember { mutableStateOf("جاري الاتصال ببث شاشة الاستوديو المباشر...") }

    LaunchedEffect(streamUrl) {
        withContext(Dispatchers.IO) {
            while (isActive) {
                var conn: HttpURLConnection? = null
                try {
                    val target = if (streamUrl.contains("?")) "$streamUrl&t=${System.currentTimeMillis()}" else "$streamUrl?t=${System.currentTimeMillis()}"
                    conn = (URL(target).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 6000
                        readTimeout = 10000
                        requestMethod = "GET"
                        doInput = true
                        connect()
                    }
                    if (conn.responseCode in 200..299) {
                        val input = conn.inputStream.buffered(32 * 1024)
                        val frameBuf = ByteArrayOutputStream(64 * 1024)
                        var prev = -1
                        var inJpeg = false
                        while (isActive) {
                            val b = input.read()
                            if (b == -1) break
                            if (!inJpeg) {
                                if (prev == 0xFF && b == 0xD8) {
                                    inJpeg = true
                                    frameBuf.reset()
                                    frameBuf.write(0xFF)
                                    frameBuf.write(0xD8)
                                }
                            } else {
                                frameBuf.write(b)
                                if (prev == 0xFF && b == 0xD9) {
                                    inJpeg = false
                                    val bytes = frameBuf.toByteArray()
                                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                    if (bmp != null) {
                                        currentFrame = bmp.asImageBitmap()
                                        statusText = ""
                                    }
                                }
                            }
                            prev = b
                        }
                    } else {
                        statusText = "البث المباشر متوقف مؤقتاً (${conn.responseCode}) — جاري إعادة المحاولة..."
                    }
                } catch (_: Exception) {
                    statusText = "بانتظار بدء بث شاشة الاستوديو من الإدارة..."
                } finally {
                    runCatching { conn?.disconnect() }
                }
                delay(1200L)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val frame = currentFrame
        if (frame != null) {
            Image(
                bitmap = frame,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = RoyalGoldBright)
                Text(statusText.ifBlank { "جاري استقبال البث..." }, color = CrispWhite, textAlign = TextAlign.Center)
            }
        }

        if (overlay.showOverlaysOnStream) {
            LiveStudioOverlayCanvas(
                overlay = overlay,
                baseUrl = baseUrl,
                sessionToken = sessionToken,
                modifier = Modifier.fillMaxSize()
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = DeepNavyCard.copy(alpha = 0.8f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = CrispWhite)
                }
            }
            if (overlay.isLiveOnAir) {
                Surface(color = CinemaRed, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        "● بث مباشر",
                        color = CrispWhite,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveStudioOverlayCanvas(
    overlay: LiveStudioOverlayConfig,
    baseUrl: String,
    sessionToken: String,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val inf = rememberInfiniteTransition(label = "studio_overlay")
    val pulse by inf.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "pulse"
    )
    val floatY by inf.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(1700), RepeatMode.Reverse),
        label = "floatY"
    )
    val spin by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(10000, easing = LinearEasing), RepeatMode.Restart),
        label = "spin"
    )
    val fade by inf.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "fade"
    )

    Box(modifier = modifier) {
        if (overlay.logoEnabled && overlay.logoPath.isNotBlank()) {
            val logoUrl = LoungeApiClient.buildAssetUrl(baseUrl, overlay.logoPath, sessionToken)
            val align = when (overlay.logoPosition) {
                "TOP_LEFT" -> Alignment.TopStart
                "BOTTOM_RIGHT" -> Alignment.BottomEnd
                "BOTTOM_LEFT" -> Alignment.BottomStart
                else -> Alignment.TopEnd
            }
            val animMod = when (overlay.logoAnimation) {
                "PULSE" -> Modifier.scale(pulse)
                "FLOAT", "BOUNCE" -> Modifier.offset(y = floatY.dp)
                "ROTATE_SLOW" -> Modifier.rotate(spin)
                "FADE_IN_OUT" -> Modifier.alpha(fade)
                else -> Modifier
            }
            val botPad = if (overlay.logoPosition.startsWith("BOTTOM")) 46.dp else 12.dp
            AsyncImage(
                model = ImageRequest.Builder(ctx).data(logoUrl).decoderFactory(SvgDecoder.Factory()).crossfade(true).build(),
                contentDescription = "شعار الاستوديو",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(align)
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = botPad)
                    .size(overlay.logoSizeDp.coerceIn(32, 120).dp)
                    .alpha(overlay.logoOpacity.coerceIn(0.2f, 1f))
                    .clip(RoundedCornerShape(overlay.logoCornerRadiusDp.coerceIn(0, 48).dp))
                    .then(animMod)
            )
        }

        if (overlay.overlayMediaEnabled && overlay.overlayMediaPath.isNotBlank() && overlay.overlayMediaType == "IMAGE") {
            val mUrl = LoungeApiClient.buildAssetUrl(baseUrl, overlay.overlayMediaPath, sessionToken)
            val align = when (overlay.overlayMediaPosition) {
                "TOP_RIGHT" -> Alignment.TopEnd
                "TOP_LEFT" -> Alignment.TopStart
                "BOTTOM_RIGHT" -> Alignment.BottomEnd
                else -> Alignment.BottomStart
            }
            val botPad = if (overlay.overlayMediaPosition.startsWith("BOTTOM")) 48.dp else 12.dp
            AsyncImage(
                model = ImageRequest.Builder(ctx).data(mUrl).crossfade(true).build(),
                contentDescription = "صورة مرافقة",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .align(align)
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = botPad)
                    .size(overlay.overlayMediaSizeDp.coerceIn(64, 220).dp, (overlay.overlayMediaSizeDp * 0.62f).coerceIn(48f, 140f).dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(2.dp, RoyalGoldBright, RoundedCornerShape(12.dp))
            )
        }

        if (overlay.lowerThirdEnabled && (overlay.lowerThirdTitle.isNotBlank() || overlay.lowerThirdSubtitle.isNotBlank())) {
            Surface(
                color = RoyalBlueDeep.copy(alpha = 0.9f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, CinemaRed),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = if (overlay.tickerEnabled) 46.dp else 14.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    if (overlay.lowerThirdTitle.isNotBlank()) {
                        Text(overlay.lowerThirdTitle, color = CrispWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                    }
                    if (overlay.lowerThirdSubtitle.isNotBlank()) {
                        Text(overlay.lowerThirdSubtitle, color = RoyalGoldBright, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        if (overlay.tickerEnabled && overlay.tickerItems.isNotEmpty()) {
            val tickerText = remember(overlay.tickerItems) { overlay.tickerItems.joinToString("   •   ") }
            val tickerAlign = if (overlay.tickerPosition == "TOP") Alignment.TopCenter else Alignment.BottomCenter
            val bg = parseColorSafe(overlay.tickerBgColorHex, Color(0xFF0A1B4D))
            val fg = parseColorSafe(overlay.tickerTextColorHex, Color.White)
            val accent = parseColorSafe(overlay.tickerAccentColorHex, CinemaRed)
            val speed = overlay.tickerSpeedPxPerSec.coerceIn(20, 260).toFloat()
            val isLtr = overlay.tickerDirection.equals("LTR", ignoreCase = true)
            var containerWidthPx by remember { mutableIntStateOf(0) }
            var textWidthPx by remember { mutableIntStateOf(0) }
            var offsetPx by remember { mutableFloatStateOf(0f) }

            LaunchedEffect(tickerText, speed, isLtr, overlay.studioRevision, containerWidthPx, textWidthPx) {
                if (containerWidthPx <= 0 || textWidthPx <= 0) return@LaunchedEffect
                // RTL = يمين ← يسار (moves from +containerWidth down to -textWidth)
                // LTR = يسار → يمين (moves from -textWidth up to +containerWidth)
                offsetPx = if (isLtr) -textWidthPx.toFloat() else containerWidthPx.toFloat()
                while (isActive) {
                    delay(16L)
                    val step = speed * 0.016f * 1.4f
                    if (isLtr) {
                        offsetPx += step
                        if (offsetPx > containerWidthPx) offsetPx = -textWidthPx.toFloat()
                    } else {
                        offsetPx -= step
                        if (offsetPx < -textWidthPx) offsetPx = containerWidthPx.toFloat()
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(tickerAlign)
                    .fillMaxWidth()
                    .background(bg.copy(alpha = 0.94f))
                    .border(BorderStroke(1.dp, RoyalGoldBright.copy(alpha = 0.6f)))
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (overlay.tickerBadgeText.isNotBlank()) {
                    Surface(color = accent, shape = RoundedCornerShape(4.dp), modifier = Modifier.padding(horizontal = 6.dp)) {
                        Text(
                            overlay.tickerBadgeText,
                            color = CrispWhite,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(0.dp))
                        .onSizeChanged { containerWidthPx = it.width }
                ) {
                    Text(
                        text = tickerText,
                        color = fg,
                        maxLines = 1,
                        softWrap = false,
                        fontWeight = when (overlay.tickerFontWeight) {
                            "NORMAL" -> FontWeight.Normal
                            "MEDIUM" -> FontWeight.Medium
                            else -> FontWeight.Bold
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .onSizeChanged { textWidthPx = it.width }
                            .offset { IntOffset(offsetPx.roundToInt(), 0) }
                    )
                }
            }
        }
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
    var reloadNonce by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val watchUrl = remember(videoId, originalUrl) {
        if (!videoId.isNullOrBlank()) "https://www.youtube.com/watch?v=$videoId" else originalUrl
    }
    val iframeHtml = remember(videoId, reloadNonce) {
        if (!videoId.isNullOrBlank()) {
            """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8"/>
              <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"/>
              <meta name="referrer" content="strict-origin-when-cross-origin"/>
              <style>
                html, body { margin:0; padding:0; width:100%; height:100%; background:#000; overflow:hidden; }
                iframe { width:100%; height:100%; border:0; }
              </style>
            </head>
            <body>
              <iframe
                src="https://www.youtube.com/embed/$videoId?autoplay=1&rel=0&playsinline=1&enablejsapi=1&origin=https://www.youtube.com"
                allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
                referrerpolicy="strict-origin-when-cross-origin"
                allowfullscreen>
              </iframe>
            </body>
            </html>
            """.trimIndent()
        } else ""
    }

    Column(modifier = Modifier.fillMaxSize().background(DeepNavyVoid).navigationBarsPadding()) {
        if (!isFullscreen && customView == null) {
            ViewerTopWaveHeader(
                title = title,
                subtitle = "مشغل YouTube المدمج",
                onBack = onBack,
                actions = {
                    IconButton(onClick = {
                        loadError = null
                        reloadNonce++
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "إعادة المحاولة", tint = CrispWhite)
                    }
                    IconButton(onClick = onToggleFullscreen) {
                        Icon(Icons.Default.Fullscreen, contentDescription = "ملء الشاشة", tint = CrispWhite)
                    }
                    IconButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(watchUrl))) }
                    }) {
                        Icon(Icons.Default.OpenInNew, contentDescription = "فتح في YouTube", tint = RoyalGoldBright)
                    }
                }
            )
        } else if (customView == null) {
            Row(
                modifier = Modifier.fillMaxWidth().background(Color.Black).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = CrispWhite) }
                Text(title, color = CrispWhite, style = MaterialTheme.typography.titleSmall, maxLines = 1, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(watchUrl))) }
                }) { Icon(Icons.Default.OpenInNew, contentDescription = "YouTube", tint = RoyalGoldBright) }
                IconButton(onClick = onToggleFullscreen) { Icon(Icons.Default.FullscreenExit, contentDescription = "تصغير", tint = CrispWhite) }
            }
        }

        Box(modifier = Modifier.fillMaxWidth().weight(1f).background(Color.Black)) {
            if (customView != null) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { container ->
                        container.removeAllViews()
                        val v = customView
                        if (v != null) {
                            (v.parent as? ViewGroup)?.removeView(v)
                            container.addView(v)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            setBackgroundColor(android.graphics.Color.BLACK)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            settings.cacheMode = WebSettings.LOAD_DEFAULT
                            settings.userAgentString = "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                            webChromeClient = object : WebChromeClient() {
                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                    customView = view
                                    customViewCallback = callback
                                }

                                override fun onHideCustomView() {
                                    customView = null
                                    customViewCallback?.onCustomViewHidden()
                                    customViewCallback = null
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                    if (request?.isForMainFrame == true) {
                                        loadError = "تعذر تحميل فيديو YouTube. تأكد من الاتصال بالإنترنت أو افتحه خارجياً."
                                    }
                                }
                            }
                            if (iframeHtml.isNotBlank()) {
                                loadDataWithBaseURL("https://www.youtube.com", iframeHtml, "text/html", "UTF-8", "https://www.youtube.com")
                            } else {
                                loadUrl(originalUrl)
                            }
                        }
                    },
                    update = { wv ->
                        if (wv.tag != reloadNonce) {
                            wv.tag = reloadNonce
                            if (iframeHtml.isNotBlank()) {
                                wv.loadDataWithBaseURL("https://www.youtube.com", iframeHtml, "text/html", "UTF-8", "https://www.youtube.com")
                            } else {
                                wv.loadUrl(originalUrl)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (loadError != null && customView == null) {
                Surface(
                    color = DeepNavyCard.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CinemaRed),
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.WifiOff, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(36.dp))
                        Text(loadError!!, color = CrispWhite, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { loadError = null; reloadNonce++ }, colors = ButtonDefaults.buttonColors(containerColor = RoyalBlueBright)) {
                                Text("إعادة المحاولة")
                            }
                            Button(onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(watchUrl))) }
                            }, colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)) {
                                Text("فتح في YouTube")
                            }
                        }
                    }
                }
            }
        }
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
