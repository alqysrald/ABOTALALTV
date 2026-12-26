package com.example.ui.screens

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
import androidx.compose.ui.draw.clip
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
import com.example.media.StreamValidator
import com.example.ui.components.AbotalalWaveHeader
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.*
import com.example.ui.util.formatDurationSeconds
import kotlinx.coroutines.delay
import java.io.File

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    title: String,
    sourcePathOrUrl: String,
    isLocalFile: Boolean,
    subtitlePath: String = "",
    resolveLocalFile: (String) -> File?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val isYoutube = remember(sourcePathOrUrl) { !isLocalFile && StreamValidator.isYoutubeUrl(sourcePathOrUrl) }
    val youtubeId = remember(sourcePathOrUrl) { if (isYoutube) StreamValidator.extractYoutubeVideoId(sourcePathOrUrl) else null }

    var isFullscreen by remember { mutableStateOf(false) }
    var isPortraitVideo by remember { mutableStateOf(false) }

    DisposableEffect(isFullscreen, isPortraitVideo) {
        activity?.requestedOrientation = when {
            isFullscreen && isPortraitVideo -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            isFullscreen -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            isPortraitVideo -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    if (isYoutube) {
        YoutubeEmbeddedPlayerView(
            title = title,
            originalUrl = sourcePathOrUrl,
            videoId = youtubeId,
            isFullscreen = isFullscreen,
            onToggleFullscreen = { isFullscreen = !isFullscreen },
            onBack = onBack
        )
        return
    }

    var errorText by remember { mutableStateOf<String?>(null) }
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
    var subtitlesEnabled by remember { mutableStateOf(subtitlePath.isNotBlank()) }
    var brightnessFraction by remember { mutableFloatStateOf(0.8f) }

    val exoPlayer = remember(sourcePathOrUrl, subtitlePath) {
        ExoPlayer.Builder(context).build().apply {
            val uri = if (isLocalFile) {
                val file = resolveLocalFile(sourcePathOrUrl)
                if (file != null) Uri.fromFile(file) else Uri.EMPTY
            } else {
                Uri.parse(sourcePathOrUrl.trim())
            }
            if (uri != Uri.EMPTY) {
                val builder = MediaItem.Builder().setUri(uri)
                val low = sourcePathOrUrl.lowercase()
                when {
                    low.contains(".m3u8") -> builder.setMimeType(MimeTypes.APPLICATION_M3U8)
                    low.contains(".mpd") -> builder.setMimeType(MimeTypes.APPLICATION_MPD)
                }
                if (subtitlePath.isNotBlank()) {
                    val subFile = resolveLocalFile(subtitlePath)
                    if (subFile != null && subFile.exists()) {
                        val subMime = if (subFile.extension.equals("vtt", true)) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP
                        builder.setSubtitleConfigurations(
                            listOf(
                                MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(subFile))
                                    .setMimeType(subMime)
                                    .setLanguage("ar")
                                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                                    .build()
                            )
                        )
                    }
                }
                setMediaItem(builder.build())
                prepare()
                playWhenReady = true
            } else {
                errorText = "ملف الوسائط غير موجود على وحدة التخزين"
            }
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        isPortraitVideo = videoSize.height > videoSize.width
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    errorText = "تعذر تشغيل الفيديو: ${error.localizedMessage ?: error.errorCodeName}"
                }
            })
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            bufferedPct = exoPlayer.bufferedPercentage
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
        onDispose { exoPlayer.release() }
    }

    val detectedFormat = remember(sourcePathOrUrl, isLocalFile) {
        if (isLocalFile) sourcePathOrUrl.substringAfterLast('.', "VIDEO").uppercase()
        else StreamValidator.detectSourceType(sourcePathOrUrl, "STREAM")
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
            update = { view ->
                view.resizeMode = resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        if (errorText != null) {
            Surface(
                color = CinemaRedDeep.copy(alpha = 0.9f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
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
                            listOf(
                                Color.Black.copy(alpha = 0.78f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.88f)
                            )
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
                    // Top Control Bar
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
                            color = RoyalBlue.copy(alpha = 0.75f),
                            modifier = Modifier.size(44.dp).testTag("player_back_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = CrispWhite)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = CrispWhite,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPillBadge(detectedFormat, RoyalBlue)
                                StatusPillBadge("${playbackSpeed}x", CinemaRed)
                                StatusPillBadge(if (isPortraitVideo) "عمودي 9:16" else "أفقي 16:9", DeepNavyElevated)
                            }
                        }
                        IconButton(onClick = { isLocked = true }) {
                            Icon(Icons.Default.Lock, contentDescription = "قفل الشاشة", tint = CrispWhite)
                        }
                        IconButton(onClick = { showSettingsPanel = !showSettingsPanel }) {
                            Icon(Icons.Default.Tune, contentDescription = "خيارات المشغل", tint = RoyalGoldBright)
                        }
                        IconButton(onClick = { isFullscreen = !isFullscreen }) {
                            Icon(
                                if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = "ملء الشاشة",
                                tint = CrispWhite
                            )
                        }
                    }

                    // Center Primary Transport Controls
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(26.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                            shape = CircleShape,
                            color = DeepNavyCard.copy(alpha = 0.75f),
                            modifier = Modifier.size(56.dp).testTag("player_rewind_10")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Replay10, contentDescription = "تأخير 10 ثوان", tint = CrispWhite, modifier = Modifier.size(30.dp))
                            }
                        }

                        Surface(
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            shape = CircleShape,
                            color = CinemaRed,
                            border = BorderStroke(2.dp, CrispWhite),
                            shadowElevation = 10.dp,
                            modifier = Modifier.size(72.dp).testTag("player_play_pause")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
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
                            modifier = Modifier.size(56.dp).testTag("player_forward_10")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Forward10, contentDescription = "تقديم 10 ثوان", tint = CrispWhite, modifier = Modifier.size(30.dp))
                            }
                        }
                    }

                    // Bottom Timeline + Speed + Aspect Ratio + Mute + Subtitles
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        if (durationMs > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatDurationSeconds(positionMs / 1000L),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrispWhite
                                )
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
                                Text(
                                    text = formatDurationSeconds(durationMs / 1000L),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftSilver
                                )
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
                            PlayerControlChip(
                                label = "السرعة ${playbackSpeed}x",
                                icon = Icons.Default.Speed,
                                onClick = { showSpeedSheet = true }
                            )
                            PlayerControlChip(
                                label = when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_FILL -> "ملء الشاشة"
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "تكبير Zoom"
                                    else -> "ملائم Fit"
                                },
                                icon = Icons.Default.AspectRatio,
                                onClick = {
                                    resizeMode = when (resizeMode) {
                                        AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    }
                                }
                            )
                            PlayerControlChip(
                                label = if (isMuted) "مكتوم" else "الصوت",
                                icon = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                onClick = {
                                    isMuted = !isMuted
                                    exoPlayer.volume = if (isMuted) 0f else 1f
                                }
                            )
                            if (subtitlePath.isNotBlank()) {
                                PlayerControlChip(
                                    label = if (subtitlesEnabled) "الترجمة: مفعلة" else "الترجمة: مغلقة",
                                    icon = Icons.Default.Subtitles,
                                    onClick = {
                                        subtitlesEnabled = !subtitlesEnabled
                                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                            .buildUpon()
                                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled)
                                            .build()
                                    }
                                )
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تحكم الصوت والسطوع", style = MaterialTheme.typography.titleSmall, color = RoyalGoldBright)
                        IconButton(onClick = { showSettingsPanel = false }, modifier = Modifier.size(32.dp)) {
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
                        ) {
                            Text("${sp}x ${if (sp == 1.0f) "(السرعة العادية)" else ""}")
                        }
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
private fun YoutubeEmbeddedPlayerView(
    title: String,
    originalUrl: String,
    videoId: String?,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var reloadKey by remember { mutableIntStateOf(0) }
    var webError by remember { mutableStateOf<String?>(null) }
    var customFullscreenView by remember { mutableStateOf<android.view.View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val cleanId = remember(videoId, originalUrl) {
        videoId?.takeIf { it.isNotBlank() }
            ?: com.example.media.YouTubePlaylistFetcher.extractVideoId(originalUrl)
    }

    val iframeHtml = remember(cleanId, reloadKey) {
        if (!cleanId.isNullOrBlank()) {
            """
            <!DOCTYPE html>
            <html lang="ar">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
              <meta name="referrer" content="strict-origin-when-cross-origin" />
              <style>
                html, body { margin:0; padding:0; width:100%; height:100%; background:#000; overflow:hidden; }
                iframe { position:absolute; top:0; left:0; width:100%; height:100%; border:0; }
              </style>
            </head>
            <body>
              <iframe
                id="ytplayer"
                src="https://www.youtube.com/embed/$cleanId?autoplay=1&rel=0&playsinline=1&enablejsapi=1&modestbranding=1&origin=https://www.youtube.com"
                title="ABOTALAL TV YouTube Player"
                allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share; fullscreen"
                referrerpolicy="strict-origin-when-cross-origin"
                allowfullscreen>
              </iframe>
            </body>
            </html>
            """.trimIndent()
        } else ""
    }

    val openExternalYoutube = {
        val target = if (!cleanId.isNullOrBlank()) "https://www.youtube.com/watch?v=$cleanId" else originalUrl
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .navigationBarsPadding()
    ) {
        if (!isFullscreen && customFullscreenView == null) {
            AbotalalWaveHeader(
                title = title,
                subtitle = "مشغل YouTube المدمج فائق الوضوح",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { webError = null; reloadKey++ }) {
                        Icon(Icons.Default.Refresh, contentDescription = "إعادة تحميل الفيديو", tint = CrispWhite)
                    }
                    IconButton(onClick = onToggleFullscreen) {
                        Icon(Icons.Default.Fullscreen, contentDescription = "ملء الشاشة", tint = CrispWhite)
                    }
                    IconButton(onClick = { openExternalYoutube() }) {
                        Icon(Icons.Default.OpenInNew, contentDescription = "فتح في YouTube", tint = RoyalGoldBright)
                    }
                }
            )
        } else if (customFullscreenView == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = CrispWhite)
                }
                Text(title, color = CrispWhite, style = MaterialTheme.typography.titleSmall, maxLines = 1, modifier = Modifier.weight(1f))
                IconButton(onClick = { webError = null; reloadKey++ }) {
                    Icon(Icons.Default.Refresh, contentDescription = "إعادة التحميل", tint = RoyalGoldBright)
                }
                IconButton(onClick = onToggleFullscreen) {
                    Icon(Icons.Default.FullscreenExit, contentDescription = "خروج من ملء الشاشة", tint = CrispWhite)
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth().weight(1f).background(Color.Black)) {
            if (customFullscreenView != null) {
                AndroidView(
                    factory = { customFullscreenView!! },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                key(reloadKey, cleanId) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                setBackgroundColor(android.graphics.Color.BLACK)
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.databaseEnabled = true
                                settings.mediaPlaybackRequiresUserGesture = false
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.javaScriptCanOpenWindowsAutomatically = true
                                settings.setSupportMultipleWindows(false)
                                settings.cacheMode = WebSettings.LOAD_DEFAULT
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                settings.userAgentString =
                                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                                android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                webChromeClient = object : WebChromeClient() {
                                    override fun onShowCustomView(view: android.view.View?, callback: CustomViewCallback?) {
                                        customFullscreenView = view
                                        customViewCallback = callback
                                    }

                                    override fun onHideCustomView() {
                                        customViewCallback?.onCustomViewHidden()
                                        customFullscreenView = null
                                        customViewCallback = null
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: android.webkit.WebResourceRequest?,
                                        error: android.webkit.WebResourceError?
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            webError = "تعذر تحميل مشغل YouTube (${error?.description ?: "تحقق من اتصال الإنترنت"})"
                                        }
                                    }
                                }
                                if (iframeHtml.isNotBlank()) {
                                    loadDataWithBaseURL(
                                        "https://www.youtube.com",
                                        iframeHtml,
                                        "text/html",
                                        "UTF-8",
                                        "https://www.youtube.com"
                                    )
                                } else {
                                    loadUrl(
                                        originalUrl,
                                        mapOf("Referer" to "https://www.youtube.com/")
                                    )
                                }
                            }
                        },
                        onRelease = { wv ->
                            runCatching {
                                wv.stopLoading()
                                wv.loadUrl("about:blank")
                                wv.destroy()
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (webError != null) {
                Surface(
                    color = DeepNavyCard.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, CinemaRed),
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.WifiOff, contentDescription = null, tint = CinemaRed, modifier = Modifier.size(36.dp))
                        Text(webError!!, color = CrispWhite, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { webError = null; reloadKey++ },
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                            ) { Text("إعادة المحاولة") }
                            Button(
                                onClick = { openExternalYoutube() },
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                            ) { Text("فتح في YouTube") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerControlChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = DeepNavyElevated.copy(alpha = 0.86f),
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

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
