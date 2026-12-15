package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.example.R
import com.example.media.UploadProgressState
import com.example.ui.theme.*
import com.example.ui.util.formatBytes
import java.io.File

fun parseHexColorOrDefault(hex: String, fallback: Color): Color {
    val clean = hex.trim()
    if (clean.isBlank()) return fallback
    return runCatching {
        Color(android.graphics.Color.parseColor(if (clean.startsWith("#")) clean else "#$clean"))
    }.getOrDefault(fallback)
}

@Composable
fun abotalalLightFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = InkDark,
    unfocusedTextColor = InkDark,
    disabledTextColor = InkMuted,
    cursorColor = RoyalBlue,
    focusedBorderColor = RoyalBlue,
    unfocusedBorderColor = IceBorder,
    focusedLabelColor = RoyalBlueDeep,
    unfocusedLabelColor = InkMuted,
    focusedPlaceholderColor = InkMuted,
    unfocusedPlaceholderColor = InkMuted,
    focusedContainerColor = IceCardSurface,
    unfocusedContainerColor = IceCardSurface
)

@Composable
fun abotalalDarkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = CrispWhite,
    unfocusedTextColor = CrispWhite,
    disabledTextColor = SoftSilver,
    cursorColor = RoyalGoldBright,
    focusedBorderColor = RoyalBlueBright,
    unfocusedBorderColor = SubtleBorder,
    focusedLabelColor = RoyalGoldBright,
    unfocusedLabelColor = SoftSilver,
    focusedPlaceholderColor = MutedSlate,
    unfocusedPlaceholderColor = MutedSlate,
    focusedContainerColor = DeepNavyCard,
    unfocusedContainerColor = DeepNavyCard
)

@Composable
fun AbotalalWordmark(
    fontSize: Int = 20,
    subtitle: String? = null
) {
    Column {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = CrispWhite, fontWeight = FontWeight.Black)) {
                    append("ABOTALAL ")
                }
                withStyle(SpanStyle(color = CinemaRedSoft, fontWeight = FontWeight.Black)) {
                    append("TV")
                }
            },
            fontSize = fontSize.sp,
            fontFamily = CairoFontFamily,
            maxLines = 1
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = CrispWhite.copy(alpha = 0.88f),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AbotalalWaveHeader(
    title: String? = null,
    subtitle: String? = null,
    isServerLive: Boolean? = null,
    onBack: (() -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
    onHome: (() -> Unit)? = null,
    onSettings: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
    ) {
        // Curved Royal Blue Header with Crimson Accent Wave matching Screenshots 1-4
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .matchParentSize()
        ) {
            val w = size.width
            val h = size.height
            val redWave = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, h - 10f)
                quadraticTo(w * 0.65f, h + 10f, w * 0.35f, h - 14f)
                quadraticTo(w * 0.14f, h - 26f, 0f, h - 4f)
                close()
            }
            drawPath(
                path = redWave,
                brush = Brush.horizontalGradient(listOf(CinemaRedDeep, CinemaRed, Color(0xFFFF4D58)))
            )

            val blueWave = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, h - 22f)
                quadraticTo(w * 0.65f, h + 4f, w * 0.34f, h - 24f)
                quadraticTo(w * 0.14f, h - 38f, 0f, h - 14f)
                close()
            }
            drawPath(
                path = blueWave,
                brush = Brush.linearGradient(
                    colors = listOf(RoyalBlueDeep, RoyalBlue, RoyalBlueBright)
                )
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = RoyalBlueBright.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, CrispWhite.copy(alpha = 0.35f)),
                    modifier = Modifier.size(44.dp).testTag("back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = CrispWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
            } else {
                Image(
                    painter = painterResource(id = R.drawable.ic_abotalal_logo),
                    contentDescription = "شعار ABOTALAL TV",
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.5.dp, RoyalGold, RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(10.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                if (title.isNullOrBlank()) {
                    AbotalalWordmark(fontSize = 20, subtitle = subtitle)
                } else {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = CrispWhite,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (isServerLive != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = DeepNavyVoid.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, CrispWhite.copy(alpha = 0.25f)),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (isServerLive) EmeraldBright else CinemaRedSoft)
                        )
                        Text(
                            text = if (isServerLive) "الاستراحة الآن" else "متوقفة",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrispWhite,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                actions()
                if (onSearch != null) {
                    IconButton(onClick = onSearch, modifier = Modifier.size(44.dp).testTag("header_search_btn")) {
                        Icon(Icons.Default.Search, contentDescription = "بحث متقدم", tint = CrispWhite)
                    }
                }
                if (onHome != null) {
                    IconButton(onClick = onHome, modifier = Modifier.size(44.dp).testTag("header_home_btn")) {
                        Icon(Icons.Default.Home, contentDescription = "الرئيسية", tint = CrispWhite)
                    }
                }
                if (onSettings != null) {
                    Surface(
                        onClick = onSettings,
                        shape = CircleShape,
                        color = CrispWhite.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CrispWhite.copy(alpha = 0.35f)),
                        modifier = Modifier.size(44.dp).testTag("header_settings_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = CrispWhite)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AbotalalScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    AbotalalWaveHeader(
        title = title,
        subtitle = subtitle,
        onBack = onBack,
        actions = actions
    )
}

@Composable
fun CurvedLoungeBottomBar(
    currentRoute: String,
    unreadMessages: Int,
    onNavigateContent: () -> Unit,
    onNavigateQuickControls: () -> Unit,
    onNavigateHome: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateAbout: () -> Unit
) {
    val isHome = currentRoute.contains("RouteDashboard")
    val isContent = currentRoute.contains("RouteContentHub")
    val isQuick = currentRoute.contains("RouteQuickControls")
    val isReports = currentRoute.contains("RouteReports")
    val isAbout = currentRoute.contains("RouteAboutDeveloper")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(84.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // White/Royal Light Bar Base matching Screenshot 2
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(14.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = IceCardSurface,
            border = BorderStroke(1.dp, IceBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavSlot(
                    label = "المحتوى",
                    icon = Icons.Default.PlayCircleFilled,
                    selected = isContent,
                    accent = RoyalBlue,
                    badgeCount = 0,
                    onClick = onNavigateContent,
                    modifier = Modifier.weight(1f).testTag("nav_content")
                )
                BottomNavSlot(
                    label = "التحكم السريع",
                    icon = Icons.Default.Tune,
                    selected = isQuick,
                    accent = RoyalBlue,
                    badgeCount = unreadMessages,
                    onClick = onNavigateQuickControls,
                    modifier = Modifier.weight(1f).testTag("nav_quick")
                )
                Spacer(modifier = Modifier.width(74.dp))
                BottomNavSlot(
                    label = "التقارير",
                    icon = Icons.Default.BarChart,
                    selected = isReports,
                    accent = RoyalBlue,
                    badgeCount = 0,
                    onClick = onNavigateReports,
                    modifier = Modifier.weight(1f).testTag("nav_reports")
                )
                BottomNavSlot(
                    label = "حول التطبيق",
                    icon = Icons.Default.Info,
                    selected = isAbout,
                    accent = CinemaRed,
                    badgeCount = 0,
                    onClick = onNavigateAbout,
                    modifier = Modifier.weight(1f).testTag("nav_about")
                )
            }
        }

        // Protruding Crimson Red Floating Home Pill & Circle matching Screenshots 2 & 3
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .clickable(onClick = onNavigateHome)
                .testTag("nav_dashboard")
        ) {
            Surface(
                shape = CircleShape,
                color = if (isHome) CinemaRed else RoyalBlue,
                border = BorderStroke(3.dp, CrispWhite),
                shadowElevation = 10.dp,
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Home, contentDescription = "الرئيسية", tint = CrispWhite, modifier = Modifier.size(28.dp))
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isHome) CinemaRed else RoyalBlue,
                modifier = Modifier.offset(y = (-6).dp)
            ) {
                Text(
                    text = "الرئيسية",
                    color = CrispWhite,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun BottomNavSlot(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        BadgedBox(
            badge = {
                if (badgeCount > 0) {
                    Badge(containerColor = CinemaRed) {
                        Text("$badgeCount", color = CrispWhite, fontSize = 9.sp)
                    }
                }
            }
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (selected) accent else accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) CrispWhite else accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) accent else InkDark,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LightCleanCard(
    modifier: Modifier = Modifier,
    borderColor: Color = IceBorder,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardMod = if (onClick != null) {
        modifier
            .shadow(4.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    } else {
        modifier.shadow(3.dp, RoundedCornerShape(18.dp))
    }

    Surface(
        modifier = cardMod,
        shape = RoundedCornerShape(18.dp),
        color = IceCardSurface,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(14.dp), content = content)
    }
}

@Composable
fun BlueHeaderFormCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    requiredMark: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth().shadow(3.dp, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = IceCardSurface,
        border = BorderStroke(1.dp, IceBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(RoyalBlueDeep, RoyalBlue, RoyalBlueBright)))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = CrispWhite, modifier = Modifier.size(18.dp))
                    Text(
                        text = title + if (requiredMark) " *" else "",
                        style = MaterialTheme.typography.titleSmall,
                        color = CrispWhite,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Column(modifier = Modifier.padding(12.dp), content = content)
        }
    }
}

@Composable
fun CinemaCard(
    modifier: Modifier = Modifier,
    borderColor: Color = SubtleBorder,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardMod = if (onClick != null) {
        modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    } else modifier

    Surface(
        modifier = cardMod,
        shape = RoundedCornerShape(18.dp),
        color = DeepNavyCard,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 3.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun TelemetryMetricTile(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color = RoyalBlueBright,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = DeepNavyCard,
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
                }
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = CrispWhite,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = SoftSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun AccessTypeBadge(accessType: String) {
    val isPaid = accessType.equals("PAID", ignoreCase = true)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isPaid) CinemaRed.copy(alpha = 0.2f) else EmeraldSuccess.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, if (isPaid) CinemaRedSoft else EmeraldSuccess)
    ) {
        Text(
            text = if (isPaid) "مدفوع" else "مجاني",
            style = MaterialTheme.typography.labelSmall,
            color = if (isPaid) Color(0xFFFCA5A5) else Color(0xFF6EE7B7),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun StatusPillBadge(
    text: String,
    bgColor: Color,
    textColor: Color = CrispWhite
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun rememberSvgImageLoader(): ImageLoader {
    val context = LocalContext.current
    return remember(context) {
        ImageLoader.Builder(context)
            .components {
                add(SvgDecoder.Factory())
            }
            .build()
    }
}

@Composable
fun ContentPosterImage(
    relativePath: String,
    contentDescription: String,
    resolveLocalFile: (String) -> File?,
    modifier: Modifier = Modifier,
    fallbackDrawable: Int = R.drawable.ic_abotalal_logo,
    cornerRadius: Dp = 14.dp,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val svgLoader = rememberSvgImageLoader()
    val file = if (relativePath.isNotBlank()) resolveLocalFile(relativePath) else null
    if (file != null && file.exists()) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(file).crossfade(true).build(),
            imageLoader = svgLoader,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier.clip(RoundedCornerShape(cornerRadius))
        )
    } else if (relativePath.startsWith("http", ignoreCase = true)) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(relativePath).crossfade(true).build(),
            imageLoader = svgLoader,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier.clip(RoundedCornerShape(cornerRadius))
        )
    } else {
        Image(
            painter = painterResource(id = fallbackDrawable),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier.clip(RoundedCornerShape(cornerRadius))
        )
    }
}

@Composable
fun EmptySectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    CinemaCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = title, tint = RoyalGold, modifier = Modifier.size(44.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
            Spacer(modifier = Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun UploadProgressCard(
    upload: UploadProgressState,
    onCancel: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        color = DeepNavyElevated,
        border = BorderStroke(1.dp, RoyalBlueBright)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "جاري رفع: ${upload.fileName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = CrispWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatBytes(upload.bytesCopied)} / ${if (upload.totalBytes > 0) formatBytes(upload.totalBytes) else "..."} (${upload.percent}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = RoyalGold
                    )
                }
                IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "إلغاء الرفع", tint = CinemaRedSoft)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { upload.percent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = RoyalBlueBright,
                trackColor = DeepNavyVoid
            )
        }
    }
}

@Composable
fun SectionGradientBackground(content: @Composable BoxScope.() -> Unit) {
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
fun LightLoungeBackground(content: @Composable BoxScope.() -> Unit) {
    MaterialTheme(
        colorScheme = AbotalalLightColorScheme,
        typography = AbotalalTypography,
        shapes = AbotalalShapes
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(IceCanvas, Color(0xFFEAF0FA), IceCanvas)
                    )
                ),
            content = content
        )
    }
}
