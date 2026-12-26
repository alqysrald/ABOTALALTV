package com.abotalaltv.viewer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abotalaltv.viewer.theme.*

@Composable
fun ViewerLuxuryBackground(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeepNavyVoid, DeepNavySurface, DeepNavyVoid)
                )
            ),
        content = content
    )
}

@Composable
fun ViewerTopWaveHeader(
    title: String,
    subtitle: String = "",
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Surface(
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(listOf(RoyalBlueDeep, RoyalBlue, RoyalBlueDeep))
                )
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(CrispWhite.copy(alpha = 0.14f))
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = CrispWhite)
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = CrispWhite,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = RoyalGoldBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, content = actions)
            }
        }
    }
}

@Composable
fun ViewerGlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = SubtleBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        color = DeepNavyCard.copy(alpha = 0.9f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 4.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), content = content)
    }
}

@Composable
fun ViewerPillBadge(
    text: String,
    bgColor: Color = RoyalBlue,
    textColor: Color = CrispWhite
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun viewerDarkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = CrispWhite,
    unfocusedTextColor = CrispWhite,
    cursorColor = RoyalGoldBright,
    focusedBorderColor = RoyalGoldBright,
    unfocusedBorderColor = SubtleBorder,
    focusedLabelColor = RoyalGoldBright,
    unfocusedLabelColor = SoftSilver,
    focusedContainerColor = DeepNavyVoid.copy(alpha = 0.65f),
    unfocusedContainerColor = DeepNavyVoid.copy(alpha = 0.45f)
)

@Composable
fun ViewerEmptyCard(icon: ImageVector, title: String, subtitle: String) {
    ViewerGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(44.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = CrispWhite, fontWeight = FontWeight.Black)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SoftSilver)
        }
    }
}

fun formatBytesSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format("%.2f GB", gb)
        mb >= 1.0 -> String.format("%.1f MB", mb)
        else -> String.format("%.0f KB", kb)
    }
}

fun formatSecondsLabel(sec: Long): String {
    if (sec <= 0L) return "00:00"
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}

fun resolveFallbackImagePath(
    fallbacks: com.abotalaltv.viewer.model.FallbackImagesConfig,
    sectionType: String
): String {
    val specific = when (sectionType.uppercase()) {
        "SERIES", "ANIME" -> fallbacks.defaultSeriesPosterPath
        "MOVIES", "MOVIE" -> fallbacks.defaultMoviePosterPath
        "EPISODES", "EPISODE" -> fallbacks.defaultEpisodeThumbPath
        "PROGRAMS", "PROGRAM", "WRESTLING", "VARIETY_COMEDY" -> fallbacks.defaultProgramPosterPath
        "LIVE", "LIVE_TV", "CHANNEL" -> fallbacks.defaultLiveLogoPath
        "AUDIO", "QURAN" -> fallbacks.defaultAudioCoverPath
        "BOOKS", "BOOK", "CULTURAL_LIBRARY" -> fallbacks.defaultBookCoverPath
        "APPS", "APP" -> fallbacks.defaultAppIconPath
        else -> ""
    }
    return specific.ifBlank { fallbacks.globalFallbackPath }
}

fun canShowViewerDownloadButton(
    globalEnabled: Boolean,
    globalDefaultMode: String,
    itemEnabled: Boolean,
    itemAccessType: String,
    hasLocalFile: Boolean
): Pair<Boolean, Boolean> {
    if (!hasLocalFile) return false to false
    if (!globalEnabled || globalDefaultMode.equals("DISABLED", true)) return false to false
    if (!itemEnabled) return false to false
    val effective = if (itemAccessType.equals("INHERIT", true) || itemAccessType.isBlank()) {
        globalDefaultMode.uppercase()
    } else {
        itemAccessType.uppercase()
    }
    if (effective == "DISABLED") return false to false
    return true to (effective == "PAID")
}

@Composable
fun LuxuryDownloadModal(
    state: com.abotalaltv.viewer.model.ActiveDownloadState,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onOpenAuth: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (state.isCompleted || state.isError) onDismiss() else onCancel() },
        containerColor = DeepNavyCard,
        titleContentColor = RoyalGoldBright,
        textContentColor = CrispWhite,
        shape = RoundedCornerShape(22.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (state.isCompleted) "اكتمل التحميل بنجاح" else "تحميل سريع: ${state.title}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        state.accessMode == "PAID" -> "تحميل VIP مباشر عبر الشبكة المحلية"
                        else -> "تحميل مجاني سريع عبر شبكة Wi-Fi"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftSilver
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DownloadMetricTile(
                        label = "النسبة",
                        value = "${(state.progress * 100).toInt()}%",
                        modifier = Modifier.weight(1f)
                    )
                    DownloadMetricTile(
                        label = "المحمّل",
                        value = if (state.totalBytes > 0L) {
                            "${formatBytesSize(state.downloadedBytes)} / ${formatBytesSize(state.totalBytes)}"
                        } else {
                            formatBytesSize(state.downloadedBytes)
                        },
                        modifier = Modifier.weight(1.3f)
                    )
                    DownloadMetricTile(
                        label = "السرعة",
                        value = "${String.format("%.1f", state.speedBytesPerSec / (1024.0 * 1024.0))} MB/s",
                        modifier = Modifier.weight(1f)
                    )
                }

                LinearProgressIndicator(
                    progress = { state.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(999.dp)),
                    color = if (state.isError) CinemaRed else if (state.isCompleted) EmeraldSuccess else RoyalGoldBright,
                    trackColor = DeepNavyVoid
                )

                Surface(
                    color = DeepNavyVoid.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (state.isError) CinemaRed.copy(alpha = 0.7f) else if (state.isCompleted) EmeraldSuccess.copy(alpha = 0.7f) else SubtleBorder
                    )
                ) {
                    Text(
                        text = state.statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.isError) Color(0xFFFCA5A5) else if (state.isCompleted) Color(0xFF6EE7B7) else CrispWhite,
                        modifier = Modifier.fillMaxWidth().padding(10.dp)
                    )
                }
                if (state.savedPath.isNotBlank() && state.isCompleted) {
                    Text(
                        text = state.fileName,
                        style = MaterialTheme.typography.labelSmall,
                        color = RoyalGoldBright,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.requiresCode) {
                    Button(
                        onClick = onOpenAuth,
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = DeepNavyVoid)
                    ) { Text("تفعيل اشتراك", fontWeight = FontWeight.Black) }
                }
                if (state.isCompleted || state.isError) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlueBright)
                    ) { Text("إغلاق", fontWeight = FontWeight.Bold) }
                } else {
                    Button(
                        onClick = onCancel,
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                    ) { Text("إلغاء التحميل", fontWeight = FontWeight.Bold) }
                }
            }
        }
    )
}

@Composable
private fun DownloadMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = DeepNavyVoid.copy(alpha = 0.78f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.labelMedium, color = RoyalGoldBright, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, style = MaterialTheme.typography.labelSmall, color = SoftSilver, maxLines = 1)
        }
    }
}

