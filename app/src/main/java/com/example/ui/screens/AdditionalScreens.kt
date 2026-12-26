package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.*
import com.example.data.model.EpisodeDisplayConfig
import com.example.data.model.ServerRuntimeStatus
import com.example.data.model.ServerSettingsConfig
import com.example.data.repository.AbotalalRepository
import com.example.network.NetworkStatusInfo
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.util.formatTimestamp
import java.io.File

@Composable
fun QuickControlsScreen(
    serverStatus: ServerRuntimeStatus,
    serverSettings: ServerSettingsConfig,
    networkInfo: NetworkStatusInfo,
    categories: List<CategoryEntity>,
    episodeDisplayConfig: EpisodeDisplayConfig = EpisodeDisplayConfig(),
    onStartServer: () -> Unit,
    onStopServer: () -> Unit,
    onRestartServer: () -> Unit,
    onOpenInBrowser: () -> Unit = {},
    onUpdateEndpoint: (String, Int, String) -> Unit,
    onResetEndpoint: () -> Unit,
    onSaveServerSettings: (ServerSettingsConfig) -> Unit,
    onSaveEpisodeDisplay: (EpisodeDisplayConfig) -> Unit = {},
    onUpdateCategory: (CategoryEntity) -> Unit,
    onMoveCategory: (CategoryEntity, Int) -> Unit,
    onOpenNewEpisodesManage: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenNotifications: () -> Unit,
    onBack: () -> Unit
) {
    var customIp by remember(serverSettings) { mutableStateOf(serverSettings.customHostIp) }
    var portStr by remember(serverSettings) { mutableStateOf(serverSettings.httpPort.toString()) }
    var customAlias by remember(serverSettings) { mutableStateOf(serverSettings.customLoungeAlias) }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(
                title = "التحكم السريع وإعدادات العرض",
                subtitle = "تحكم كامل بالبث والـ IP وشكل عرض الأقسام والحلقات",
                isServerLive = serverStatus.isRunning,
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // IP & URL Endpoint Card
                item {
                    BlueHeaderFormCard(title = "التحكم بالـ IP ورابط الاستراحة", icon = Icons.Default.Wifi) {
                        Text("الرابط الفعّال حالياً: ${serverStatus.loungeUrl}", color = RoyalBlueDeep, fontWeight = FontWeight.Black)
                        Text("IP الجهاز التلقائي: ${networkInfo.localIpv4}", color = InkMuted, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = customIp,
                            onValueChange = { customIp = it },
                            label = { Text("تخصيص عنوان IP يدوي (اتركه فارغاً للتلقائي)") },
                            colors = abotalalLightFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = portStr,
                                onValueChange = { portStr = it },
                                label = { Text("المنفذ") },
                                colors = abotalalLightFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = customAlias,
                                onValueChange = { customAlias = it },
                                label = { Text("اسم/رابط مخصص") },
                                colors = abotalalLightFieldColors(),
                                modifier = Modifier.weight(2f)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onUpdateEndpoint(customIp, portStr.toIntOrNull() ?: 8080, customAlias) },
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                                modifier = Modifier.weight(1f)
                            ) { Text("حفظ وتحديث") }
                            OutlinedButton(
                                onClick = {
                                    customIp = ""
                                    customAlias = ""
                                    onResetEndpoint()
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("حذف المخصص", color = CinemaRed) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onStartServer, enabled = !serverStatus.isRunning, colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess), modifier = Modifier.weight(1f)) { Text("تشغيل") }
                            Button(onClick = onStopServer, enabled = serverStatus.isRunning, colors = ButtonDefaults.buttonColors(containerColor = CinemaRed), modifier = Modifier.weight(1f)) { Text("إيقاف") }
                            OutlinedButton(onClick = onRestartServer, modifier = Modifier.weight(1f)) { Text("إعادة", color = RoyalBlue) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = onOpenInBrowser,
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBlueDeep),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth().testTag("quick_open_browser_btn")
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("فتح الاستراحة في المتصفح", fontWeight = FontWeight.Black)
                        }
                    }
                }

                // Episode Display Mode Control Card
                item {
                    EpisodeDisplayControlCard(
                        config = episodeDisplayConfig,
                        onSave = onSaveEpisodeDisplay
                    )
                }

                // Auto Notifications & Quick Lounge Toggles
                item {
                    BlueHeaderFormCard(title = "التشغيل التلقائي والإشعارات والحلقات الجديدة", icon = Icons.Default.NotificationsActive) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("إشعار تلقائي عند إضافة مسلسل/حلقة/فيلم جديد", color = InkDark, modifier = Modifier.weight(1f))
                            Switch(
                                checked = serverSettings.autoNotifyOnNewContent,
                                onCheckedChange = { onSaveServerSettings(serverSettings.copy(autoNotifyOnNewContent = it)) }
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("إظهار قسم «الحلقات الجديدة المضافة»", color = InkDark, modifier = Modifier.weight(1f))
                            Switch(
                                checked = serverSettings.newEpisodesSectionEnabled,
                                onCheckedChange = { onSaveServerSettings(serverSettings.copy(newEpisodesSectionEnabled = it)) }
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("تفعيل المحادثات المباشرة في المتصفح", color = InkDark, modifier = Modifier.weight(1f))
                            Switch(
                                checked = serverSettings.chatEnabled,
                                onCheckedChange = { onSaveServerSettings(serverSettings.copy(chatEnabled = it)) }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onOpenNewEpisodesManage, modifier = Modifier.weight(1f)) { Text("إدارة الحلقات") }
                            OutlinedButton(onClick = onOpenNotifications, modifier = Modifier.weight(1f)) { Text("الإشعارات") }
                            OutlinedButton(onClick = onOpenChat, modifier = Modifier.weight(1f)) { Text("الدردشة") }
                        }
                    }
                }

                // Per-Section Display Style & Appearance Controller (Requested explicitly)
                item {
                    Text(
                        text = "التحكم بشكل الأقسام وطريقة عرضها",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkDark,
                        fontWeight = FontWeight.Black
                    )
                }

                items(categories.sortedBy { it.sortOrder }, key = { it.id }) { cat ->
                    LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.title, style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Black)
                                Text(
                                    text = "الترتيب #${cat.sortOrder} • النمط: ${displayStyleArabic(cat.displayStyle)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkMuted
                                )
                            }
                            IconButton(onClick = { onMoveCategory(cat, -1) }) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "أعلى", tint = RoyalBlue)
                            }
                            IconButton(onClick = { onMoveCategory(cat, 1) }) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "أسفل", tint = RoyalBlue)
                            }
                            Switch(
                                checked = cat.isVisible && cat.isEnabled,
                                onCheckedChange = { onUpdateCategory(cat.copy(isVisible = it, isEnabled = it)) }
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("GRID" to "شبكة", "CAROUSEL" to "شريط أفقي", "WIDE" to "بطاقة عريضة", "LIST" to "قائمة")) { (styleKey, label) ->
                                FilterChip(
                                    selected = cat.displayStyle == styleKey,
                                    onClick = { onUpdateCategory(cat.copy(displayStyle = styleKey)) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun displayStyleArabic(key: String): String = when (key) {
    "CAROUSEL" -> "شريط أفقي"
    "WIDE" -> "بطاقة عريضة"
    "LIST" -> "قائمة"
    else -> "شبكة"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EpisodeDisplayControlCard(
    config: EpisodeDisplayConfig,
    onSave: (EpisodeDisplayConfig) -> Unit
) {
    var localCfg by remember(config) { mutableStateOf(config) }

    BlueHeaderFormCard(title = "التحكم بعرض الحلقات (أفقي / عمودي / شبكة)", icon = Icons.Default.ViewQuilt) {
        Text("اتجاه عرض الحلقات", style = MaterialTheme.typography.labelMedium, color = InkMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "HORIZONTAL" to "شريط أفقي",
                "VERTICAL" to "قائمة عمودية",
                "GRID" to "شبكة أعمدة"
            ).forEach { (mode, label) ->
                FilterChip(
                    selected = localCfg.layoutMode == mode,
                    onClick = { localCfg = localCfg.copy(layoutMode = mode) },
                    label = { Text(label) }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("عدد الأعمدة: ${localCfg.columnsCount}", style = MaterialTheme.typography.labelMedium, color = InkMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(2, 3, 4, 5).forEach { cols ->
                FilterChip(
                    selected = localCfg.columnsCount == cols,
                    onClick = { localCfg = localCfg.copy(columnsCount = cols) },
                    label = { Text("$cols") }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("حجم البطاقة وعرض العمود", style = MaterialTheme.typography.labelMedium, color = InkMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                Triple("SMALL", 150, "صغير"),
                Triple("MEDIUM", 210, "متوسط"),
                Triple("LARGE", 270, "كبير")
            ).forEach { (sz, w, label) ->
                FilterChip(
                    selected = localCfg.cardSize == sz,
                    onClick = { localCfg = localCfg.copy(cardSize = sz, columnWidthPx = w) },
                    label = { Text("$label (${w}px)") }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("المسافة بين البطاقات", style = MaterialTheme.typography.labelMedium, color = InkMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(8 to "ضيق", 12 to "عادي", 18 to "واسع").forEach { (sp, label) ->
                FilterChip(
                    selected = localCfg.spacingPx == sp,
                    onClick = { localCfg = localCfg.copy(spacingPx = sp) },
                    label = { Text(label) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { onSave(localCfg) },
            colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.fillMaxWidth().testTag("save_episode_display_btn")
        ) {
            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("حفظ وتطبيق عرض الحلقات", fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun NewEpisodesManageScreen(
    recentEpisodes: List<EpisodeEntity>,
    seriesList: List<SeriesEntity>,
    serverSettings: ServerSettingsConfig,
    episodeDisplayConfig: EpisodeDisplayConfig = EpisodeDisplayConfig(),
    resolveLocalFile: (String) -> File?,
    onToggleSection: (Boolean, Int) -> Unit,
    onSaveEpisodeDisplay: (EpisodeDisplayConfig) -> Unit = {},
    onToggleEpisodeVisibility: (EpisodeEntity) -> Unit,
    onDeleteEpisode: (EpisodeEntity) -> Unit,
    onPlayEpisode: (String, String, Boolean, String) -> Unit,
    onOpenSeriesManage: (Long) -> Unit,
    onBack: () -> Unit
) {
    val seriesMap = remember(seriesList) { seriesList.associateBy { it.id } }
    var maxItems by remember(serverSettings) { mutableIntStateOf(serverSettings.newEpisodesMaxCount) }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(
                title = "الحلقات الجديدة المضافة",
                subtitle = "قسم مستقل أسفل مسلسلات رمضان",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    BlueHeaderFormCard(title = "إعدادات القسم والتحكم به", icon = Icons.Default.Tune) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("تفعيل عرض القسم للمشاهدين", color = InkDark, fontWeight = FontWeight.Bold)
                            Switch(
                                checked = serverSettings.newEpisodesSectionEnabled,
                                onCheckedChange = { onToggleSection(it, maxItems) }
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("الحد الأقصى للحلقات الظاهرة: $maxItems", color = InkMuted)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = {
                                    maxItems = (maxItems - 4).coerceAtLeast(4)
                                    onToggleSection(serverSettings.newEpisodesSectionEnabled, maxItems)
                                }) { Text("-4") }
                                Button(
                                    onClick = {
                                        maxItems = (maxItems + 4).coerceAtMost(48)
                                        onToggleSection(serverSettings.newEpisodesSectionEnabled, maxItems)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                                ) { Text("+4") }
                            }
                        }
                    }
                }

                item {
                    EpisodeDisplayControlCard(
                        config = episodeDisplayConfig,
                        onSave = onSaveEpisodeDisplay
                    )
                }

                if (recentEpisodes.isEmpty()) {
                    item {
                        EmptySectionCard(Icons.Default.VideoLibrary, "لا توجد حلقات مضافة حديثاً", "عند إضافة حلقات لأي مسلسل ستظهر هنا تلقائياً")
                    }
                } else {
                    items(recentEpisodes.take(maxItems), key = { it.id }) { ep ->
                        val parent = seriesMap[ep.seriesId]
                        val src = ep.videoUrl.ifBlank { ep.videoPath }
                        val isLocal = ep.videoUrl.isBlank() && ep.videoPath.isNotBlank()
                        LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ContentPosterImage(
                                    relativePath = ep.thumbnailPath.ifBlank { parent?.posterPath.orEmpty() },
                                    contentDescription = ep.title,
                                    resolveLocalFile = resolveLocalFile,
                                    modifier = Modifier.size(width = 64.dp, height = 82.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPillBadge("جديد", CinemaRed)
                                        StatusPillBadge(ep.sourceType, RoyalBlue)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${parent?.title ?: "مسلسل"} — الحلقة ${ep.episodeNumber}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = InkDark,
                                        fontWeight = FontWeight.Black
                                    )
                                    Text(
                                        text = "${ep.title} • ${formatTimestamp(ep.addedAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (src.isNotBlank()) {
                                    IconButton(onClick = { onPlayEpisode("${parent?.title.orEmpty()} - ح${ep.episodeNumber}", src, isLocal, ep.subtitlePath) }) {
                                        Icon(Icons.Default.PlayCircleFilled, contentDescription = "تشغيل", tint = EmeraldSuccess, modifier = Modifier.size(30.dp))
                                    }
                                }
                                IconButton(onClick = { onToggleEpisodeVisibility(ep) }) {
                                    Icon(
                                        if (ep.status == "ACTIVE") Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = "إظهار/إخفاء",
                                        tint = RoyalBlue
                                    )
                                }
                                IconButton(onClick = { onOpenSeriesManage(ep.seriesId) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "إدارة المسلسل", tint = RoyalGoldMuted)
                                }
                                IconButton(onClick = { onDeleteEpisode(ep) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف", tint = CinemaRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdvancedSearchScreen(
    series: List<SeriesEntity>,
    movies: List<MovieEntity>,
    programs: List<ProgramEntity>,
    liveChannels: List<LiveChannelEntity>,
    recentEpisodes: List<EpisodeEntity>,
    audioFiles: List<AudioFileEntity>,
    books: List<BookEntity>,
    apps: List<AndroidAppEntity>,
    resolveLocalFile: (String) -> File?,
    onOpenSeries: (Long) -> Unit,
    onPlayMedia: (String, String, Boolean, String) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var sectionFilter by remember { mutableStateOf("ALL") } // ALL, SERIES, EPISODES, MOVIES, PROGRAMS, LIVE, AUDIO, BOOKS, APPS
    var subCatFilter by remember { mutableStateOf("الكل") }
    var translationFilter by remember { mutableStateOf("الكل") }
    var onlyNew by remember { mutableStateOf(false) }
    var accessFilter by remember { mutableStateOf("ALL") }
    var yearFilter by remember { mutableStateOf("") }

    val seriesMap = remember(series) { series.associateBy { it.id } }

    val filteredSeries = remember(series, query, sectionFilter, subCatFilter, translationFilter, onlyNew, accessFilter, yearFilter) {
        if (sectionFilter != "ALL" && sectionFilter != "SERIES") emptyList()
        else series.filter { s ->
            (query.isBlank() || s.title.contains(query, true) || s.description.contains(query, true) || s.authors.contains(query, true) || s.genre.contains(query, true)) &&
                (subCatFilter == "الكل" || s.subCategory == subCatFilter) &&
                (translationFilter == "الكل" || s.translationType == translationFilter) &&
                (!onlyNew || s.isNew) &&
                (accessFilter == "ALL" || s.accessType == accessFilter) &&
                (yearFilter.isBlank() || s.releaseYear.toString() == yearFilter.trim())
        }
    }

    val filteredMovies = remember(movies, query, sectionFilter, subCatFilter, translationFilter, onlyNew, accessFilter, yearFilter) {
        if (sectionFilter != "ALL" && sectionFilter != "MOVIES") emptyList()
        else movies.filter { m ->
            (query.isBlank() || m.title.contains(query, true) || m.description.contains(query, true) || m.genre.contains(query, true)) &&
                (subCatFilter == "الكل" || m.subCategory == subCatFilter) &&
                (translationFilter == "الكل" || m.translationType == translationFilter) &&
                (!onlyNew || m.isNew) &&
                (accessFilter == "ALL" || m.accessType == accessFilter) &&
                (yearFilter.isBlank() || m.releaseYear.toString() == yearFilter.trim())
        }
    }

    val filteredEpisodes = remember(recentEpisodes, seriesMap, query, sectionFilter, accessFilter) {
        if (sectionFilter != "ALL" && sectionFilter != "EPISODES") emptyList()
        else recentEpisodes.filter { ep ->
            val parentTitle = seriesMap[ep.seriesId]?.title.orEmpty()
            (query.isBlank() || ep.title.contains(query, true) || parentTitle.contains(query, true)) &&
                (accessFilter == "ALL" || ep.accessType == accessFilter)
        }
    }

    val filteredPrograms = remember(programs, query, sectionFilter, onlyNew, accessFilter, yearFilter) {
        if (sectionFilter != "ALL" && sectionFilter != "PROGRAMS") emptyList()
        else programs.filter { p ->
            (query.isBlank() || p.title.contains(query, true) || p.description.contains(query, true)) &&
                (!onlyNew || p.isNew) &&
                (accessFilter == "ALL" || p.accessType == accessFilter) &&
                (yearFilter.isBlank() || p.releaseYear.toString() == yearFilter.trim())
        }
    }

    val filteredLive = remember(liveChannels, query, sectionFilter, accessFilter) {
        if (sectionFilter != "ALL" && sectionFilter != "LIVE") emptyList()
        else liveChannels.filter { ch ->
            (query.isBlank() || ch.name.contains(query, true) || ch.description.contains(query, true) || ch.categoryGroup.contains(query, true)) &&
                (accessFilter == "ALL" || ch.accessType == accessFilter)
        }
    }

    val filteredAudio = remember(audioFiles, query, sectionFilter, accessFilter) {
        if (sectionFilter != "ALL" && sectionFilter != "AUDIO") emptyList()
        else audioFiles.filter { a ->
            (query.isBlank() || a.title.contains(query, true) || a.artistOrReciter.contains(query, true)) &&
                (accessFilter == "ALL" || a.accessType == accessFilter)
        }
    }

    val filteredBooks = remember(books, query, sectionFilter, accessFilter) {
        if (sectionFilter != "ALL" && sectionFilter != "BOOKS") emptyList()
        else books.filter { b ->
            (query.isBlank() || b.title.contains(query, true) || b.author.contains(query, true)) &&
                (accessFilter == "ALL" || b.accessType == accessFilter)
        }
    }

    val filteredApps = remember(apps, query, sectionFilter, accessFilter) {
        if (sectionFilter != "ALL" && sectionFilter != "APPS") emptyList()
        else apps.filter { a ->
            (query.isBlank() || a.name.contains(query, true) || a.developer.contains(query, true)) &&
                (accessFilter == "ALL" || a.accessType == accessFilter)
        }
    }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(
                title = "شريط البحث المتقدم",
                subtitle = "بحث ذكي في جميع الأقسام والتصنيفات",
                onBack = onBack
            )

            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("ابحث بالاسم، المؤلف، النوع، القارئ...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = RoyalBlue) },
                        trailingIcon = {
                            if (query.isNotBlank()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "مسح")
                                }
                            }
                        },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.weight(2.2f).testTag("advanced_search_input")
                    )
                    OutlinedTextField(
                        value = yearFilter,
                        onValueChange = { yearFilter = it },
                        placeholder = { Text("السنة") },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val secs = listOf(
                        "ALL" to "الكل",
                        "SERIES" to "مسلسلات",
                        "EPISODES" to "حلقات",
                        "MOVIES" to "أفلام",
                        "LIVE" to "بث مباشر",
                        "PROGRAMS" to "برامج",
                        "AUDIO" to "صوتيات",
                        "BOOKS" to "كتب",
                        "APPS" to "تطبيقات"
                    )
                    items(secs) { (k, label) ->
                        FilterChip(selected = sectionFilter == k, onClick = { sectionFilter = k }, label = { Text(label) })
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val subOptions = listOf("الكل") + AbotalalRepository.SERIES_SUBCATEGORIES + AbotalalRepository.MOVIE_SUBCATEGORIES
                    items(subOptions) { sub ->
                        FilterChip(selected = subCatFilter == sub, onClick = { subCatFilter = sub }, label = { Text(sub) })
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("الكل", "مترجم", "مدبلج", "أصلي")) { t ->
                        FilterChip(selected = translationFilter == t, onClick = { translationFilter = t }, label = { Text(t) })
                    }
                    item {
                        FilterChip(selected = onlyNew, onClick = { onlyNew = !onlyNew }, label = { Text("جديد فقط") })
                    }
                    items(listOf("ALL" to "مجاني ومدفوع", "FREE" to "مجاني", "PAID" to "مدفوع")) { (k, l) ->
                        FilterChip(selected = accessFilter == k, onClick = { accessFilter = k }, label = { Text(l) })
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredSeries, key = { "s_${it.id}" }) { s ->
                    LightCleanCard(onClick = { onOpenSeries(s.id) }, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ContentPosterImage(s.posterPath, s.title, resolveLocalFile, Modifier.size(58.dp, 76.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPillBadge("مسلسل", RoyalBlue)
                                    StatusPillBadge(s.translationType, RoyalGoldMuted)
                                    if (s.isNew) StatusPillBadge("جديد", CinemaRed)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(s.title, style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Black)
                                Text("${s.subCategory} • ${s.releaseYear}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                            }
                        }
                    }
                }
                items(filteredEpisodes, key = { "e_${it.id}" }) { ep ->
                    val parent = seriesMap[ep.seriesId]
                    val src = ep.videoUrl.ifBlank { ep.videoPath }
                    val isLocal = ep.videoUrl.isBlank() && ep.videoPath.isNotBlank()
                    LightCleanCard(
                        onClick = { if (src.isNotBlank()) onPlayMedia("${parent?.title.orEmpty()} - ح${ep.episodeNumber}", src, isLocal, ep.subtitlePath) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PlayCircleFilled, contentDescription = null, tint = CinemaRed, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${parent?.title ?: "حلقة"} — ح${ep.episodeNumber}: ${ep.title}", style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Bold)
                                Text("${ep.qualityLabel} • ${ep.sourceType}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                            }
                        }
                    }
                }
                items(filteredMovies, key = { "m_${it.id}" }) { m ->
                    val src = m.videoUrl.ifBlank { m.videoPath }
                    val isLocal = m.videoUrl.isBlank() && m.videoPath.isNotBlank()
                    LightCleanCard(
                        onClick = { if (src.isNotBlank()) onPlayMedia(m.title, src, isLocal, m.subtitlePath) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ContentPosterImage(m.posterPath, m.title, resolveLocalFile, Modifier.size(58.dp, 76.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPillBadge("فيلم", CinemaRed)
                                    StatusPillBadge(m.translationType, RoyalBlue)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(m.title, style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Black)
                                Text("${m.subCategory} • ${m.releaseYear}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                            }
                        }
                    }
                }
                items(filteredLive, key = { "l_${it.id}" }) { ch ->
                    LightCleanCard(
                        onClick = { onPlayMedia(ch.name, ch.streamUrl, false, "") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LiveTv, contentDescription = null, tint = CinemaRed, modifier = Modifier.size(34.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.name, style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Black)
                                Text("${ch.categoryGroup} • ${ch.sourceType}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                            }
                        }
                    }
                }
                items(filteredPrograms, key = { "p_${it.id}" }) { p ->
                    val src = p.videoUrl.ifBlank { p.videoPath }
                    val isLocal = p.videoUrl.isBlank() && p.videoPath.isNotBlank()
                    LightCleanCard(
                        onClick = { if (src.isNotBlank()) onPlayMedia(p.title, src, isLocal, "") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(p.title, style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Bold)
                        Text("${p.genre} • ${p.releaseYear}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                    }
                }
                items(filteredAudio, key = { "a_${it.id}" }) { a ->
                    val src = a.audioUrl.ifBlank { a.audioPath }
                    val isLocal = a.audioUrl.isBlank() && a.audioPath.isNotBlank()
                    LightCleanCard(
                        onClick = { if (src.isNotBlank()) onPlayMedia(a.title, src, isLocal, "") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(a.title, style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Bold)
                        Text("${a.artistOrReciter} • ${a.albumOrSurah}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                    }
                }
                items(filteredBooks, key = { "b_${it.id}" }) { b ->
                    LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                        Text(b.title, style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Bold)
                        Text("تأليف: ${b.author}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                    }
                }
                items(filteredApps, key = { "app_${it.id}" }) { a ->
                    LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                        Text(a.name, style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Bold)
                        Text("v${a.versionName} • ${a.developer}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                    }
                }
            }
        }
    }
}

@Composable
fun LiveTvManageScreen(
    liveCategories: List<CategoryEntity>,
    liveChannels: List<LiveChannelEntity>,
    resolveLocalFile: (String) -> File?,
    onAddChannel: (Long) -> Unit,
    onEditChannel: (Long, Long) -> Unit,
    onToggleChannel: (LiveChannelEntity) -> Unit,
    onDeleteChannel: (LiveChannelEntity) -> Unit,
    onPlayChannel: (LiveChannelEntity) -> Unit,
    onOpenStudio: () -> Unit = {},
    onBack: () -> Unit
) {
    val defaultCatId = liveCategories.firstOrNull { it.sectionType == "LIVE" }?.id ?: 0L
    var selectedGroup by remember { mutableStateOf("الكل") }
    val groups = remember(liveChannels) {
        listOf("الكل") + liveChannels.map { it.categoryGroup.ifBlank { "عامة" } }.distinct()
    }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(
                title = "مركز البث التلفزيوني المباشر",
                subtitle = "${liveChannels.size} قناة (HLS / DASH / RTSP / MP4 / YouTube Live)",
                onBack = onBack,
                actions = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = onOpenStudio,
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalGold),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("open_live_studio_btn")
                        ) {
                            Icon(Icons.Default.ScreenShare, contentDescription = null, tint = DeepNavyVoid, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("استوديو", color = DeepNavyVoid, fontWeight = FontWeight.Black)
                        }
                        if (defaultCatId > 0L) {
                            Button(
                                onClick = { onAddChannel(defaultCatId) },
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("قناة")
                            }
                        }
                    }
                }
            )

            LazyRow(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(groups) { g ->
                    FilterChip(selected = selectedGroup == g, onClick = { selectedGroup = g }, label = { Text(g) })
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val filtered = liveChannels.filter { selectedGroup == "الكل" || it.categoryGroup.ifBlank { "عامة" } == selectedGroup }
                if (filtered.isEmpty()) {
                    item {
                        EmptySectionCard(
                            icon = Icons.Default.Sensors,
                            title = "لا توجد قنوات بث مباشر",
                            subtitle = "أضف قناة HLS (.m3u8) أو DASH أو RTSP أو YouTube Live",
                            actionLabel = if (defaultCatId > 0L) "إضافة قناة الآن" else null,
                            onAction = if (defaultCatId > 0L) { { onAddChannel(defaultCatId) } } else null
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { ch ->
                        LightCleanCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = if (ch.isStreamingEnabled) RoyalBlue else IceBorder
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ContentPosterImage(
                                    relativePath = ch.logoPath,
                                    contentDescription = ch.name,
                                    resolveLocalFile = resolveLocalFile,
                                    modifier = Modifier.size(60.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(if (ch.isStreamingEnabled) EmeraldBright else CinemaRed)
                                        )
                                        Text(ch.name, style = MaterialTheme.typography.titleSmall, color = InkDark, fontWeight = FontWeight.Black)
                                        StatusPillBadge(ch.sourceType, RoyalBlue)
                                        StatusPillBadge(ch.qualityLabel, RoyalGoldMuted)
                                    }
                                    Text(
                                        text = "${ch.categoryGroup} • ${ch.lastCheckStatus}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onPlayChannel(ch) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تشغيل البث")
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(checked = ch.isStreamingEnabled, onCheckedChange = { onToggleChannel(ch) })
                                    IconButton(onClick = { onEditChannel(ch.categoryId, ch.id) }) {
                                        Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = RoyalBlue)
                                    }
                                    IconButton(onClick = { onDeleteChannel(ch) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف", tint = CinemaRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AboutDeveloperScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(
                title = "حول التطبيق وحقوق التطوير",
                subtitle = "ABOTALAL TV — نظام الاستراحة الترفيهية المحلية",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = DeepNavyCard,
                        shadowElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_abotalal_logo),
                                contentDescription = "ABOTALAL TV",
                                modifier = Modifier
                                    .size(86.dp)
                                    .clip(RoundedCornerShape(22.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.height(12.dp))
                            AbotalalWordmark(fontSize = 26)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "نظام إدارة وتشغيل الاستراحة الترفيهية المحلية عبر Wi-Fi بدون إنترنت خارجي",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SoftSilver
                            )
                        }
                    }
                }

                item {
                    BlueHeaderFormCard(title = "حقوق التصميم والتطوير", icon = Icons.Default.Verified) {
                        Text(
                            text = "تم تصميم وبرمجة وتطوير النظام بواسطة:",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "عبدالحميد داوؤد (أبوطلال)",
                            style = MaterialTheme.typography.headlineMedium,
                            color = RoyalBlueDeep,
                            fontWeight = FontWeight.Black
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "جميع الحقوق محفوظة © ABOTALAL TV",
                            style = MaterialTheme.typography.labelMedium,
                            color = CinemaRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                item {
                    BlueHeaderFormCard(title = "التواصل المباشر والدعم الفني", icon = Icons.Default.SupportAgent) {
                        DeveloperContactRow(
                            phoneDisplay = "778215553",
                            onCall = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:778215553"))) }
                            },
                            onWhatsApp = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/967778215553"))) }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        DeveloperContactRow(
                            phoneDisplay = "700897775",
                            onCall = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:700897775"))) }
                            },
                            onWhatsApp = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/967700897775"))) }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeveloperContactRow(
    phoneDisplay: String,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = IceCardAlt,
        border = BorderStroke(1.dp, IceBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Phone, contentDescription = null, tint = RoyalBlue)
                Text(phoneDisplay, style = MaterialTheme.typography.titleMedium, color = InkDark, fontWeight = FontWeight.Black)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onWhatsApp,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("واتساب", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onCall,
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("اتصال", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
