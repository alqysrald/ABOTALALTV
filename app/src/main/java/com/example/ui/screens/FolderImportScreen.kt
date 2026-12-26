package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.media.ScannedMediaCandidate
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.util.formatBytes

@Composable
fun FolderImportScreen(
    categoryTitle: String,
    sectionType: String,
    targetSeriesId: Long,
    targetSeasonId: Long,
    scannedCandidates: List<ScannedMediaCandidate>,
    isScanning: Boolean,
    importStatus: String?,
    onScanSafTree: (Uri, String) -> Unit,
    onScanInternalFolder: (String, String) -> Unit,
    onImportSelected: (Long, String, Long, Long, List<ScannedMediaCandidate>, Boolean) -> Unit,
    onClearScanned: () -> Unit,
    categoryId: Long,
    onBack: () -> Unit
) {
    DisposableEffect(Unit) {
        onDispose { onClearScanned() }
    }

    var autoExtractCovers by remember { mutableStateOf(true) }
    val editableItems = remember(scannedCandidates) {
        mutableStateListOf<ScannedMediaCandidate>().apply { addAll(scannedCandidates) }
    }

    val treeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { onScanSafTree(it, sectionType) }
    }

    val defaultInternalFolder = remember(sectionType) {
        when (sectionType.uppercase()) {
            "AUDIO" -> "audio"
            "BOOKS" -> "books"
            "APPS" -> "apks"
            else -> "videos"
        }
    }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(
                title = "الاستيراد الذكي من مجلد",
                subtitle = "$categoryTitle ($sectionType)",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    BlueHeaderFormCard(title = "مصدر الفحص والاستيراد", icon = Icons.Default.FolderCopy) {
                        Text(
                            text = "اختر مجلداً من ذاكرة الهاتف عبر منتقي النظام SAF أو افحص مجلد الاستراحة الداخلي لاكتشاف الملفات أو قوائم M3U أو ملفات APK تلقائياً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { treeLauncher.launch(null) },
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_saf_folder_btn")
                        ) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("اختيار مجلد من الجهاز (SAF)", fontWeight = FontWeight.Black)
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val folders = listOf(
                                defaultInternalFolder to "المجلد الافتراضي ($defaultInternalFolder)",
                                "videos" to "videos",
                                "audio" to "audio",
                                "books" to "books",
                                "apks" to "apks",
                                "" to "كل مجلدات الاستراحة"
                            ).distinctBy { it.first }
                            items(folders) { (folder, label) ->
                                OutlinedButton(onClick = { onScanInternalFolder(folder, sectionType) }) {
                                    Text(label, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                if (isScanning) {
                    item {
                        LightCleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = RoyalBlue, modifier = Modifier.size(26.dp))
                                Text("جاري فحص المجلد واستخراج البيانات والأسماء...", color = InkDark, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (!importStatus.isNullOrBlank()) {
                    item {
                        LightCleanCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldSuccess) {
                            Text(importStatus, color = EmeraldSuccess, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (editableItems.isNotEmpty()) {
                    item {
                        LightCleanCard(modifier = Modifier.fillMaxWidth(), borderColor = RoyalBlue.copy(alpha = 0.4f)) {
                            val selectedCount = editableItems.count { it.selected }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "العناصر المكتشفة ($selectedCount / ${editableItems.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = RoyalBlueDeep,
                                    fontWeight = FontWeight.Black
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = {
                                        for (i in editableItems.indices) editableItems[i] = editableItems[i].copy(selected = true)
                                    }) { Text("تحديد الكل") }
                                    TextButton(onClick = {
                                        for (i in editableItems.indices) editableItems[i] = editableItems[i].copy(selected = false)
                                    }) { Text("إلغاء", color = CinemaRed) }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            if (sectionType.uppercase() in setOf("SERIES", "EPISODES", "MOVIES", "PROGRAMS")) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "تعيين لقطة من الفيديو كغلاف تلقائياً",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkDark,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = autoExtractCovers,
                                        onCheckedChange = { autoExtractCovers = it }
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    onImportSelected(
                                        categoryId,
                                        sectionType,
                                        targetSeriesId,
                                        targetSeasonId,
                                        editableItems.filter { it.selected },
                                        autoExtractCovers
                                    )
                                },
                                enabled = selectedCount > 0 && !isScanning,
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("confirm_folder_import_btn")
                            ) {
                                Icon(Icons.Default.DownloadDone, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("بدء الاستيراد المحدد ($selectedCount)", fontWeight = FontWeight.Black)
                            }
                        }
                    }

                    items(editableItems.size, key = { idx -> editableItems[idx].id }) { idx ->
                        val item = editableItems[idx]
                        LightCleanCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = if (item.selected) RoyalBlue.copy(alpha = 0.45f) else IceBorder
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = item.selected,
                                    onCheckedChange = { checked ->
                                        editableItems[idx] = item.copy(selected = checked)
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusPillBadge(item.mediaType, RoyalBlue)
                                        StatusPillBadge(item.detectedQuality, RoyalGoldMuted)
                                        if (item.sizeBytes > 0) {
                                            StatusPillBadge(formatBytes(item.sizeBytes), InkMuted)
                                        }
                                    }
                                    Text(
                                        text = item.fileName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = item.detectedTitle,
                                    onValueChange = { newTitle -> editableItems[idx] = item.copy(detectedTitle = newTitle) },
                                    label = { Text("الاسم") },
                                    colors = abotalalLightFieldColors(),
                                    singleLine = true,
                                    modifier = Modifier.weight(2f)
                                )
                                if (sectionType.uppercase() in setOf("SERIES", "EPISODES")) {
                                    OutlinedTextField(
                                        value = item.detectedEpisodeNumber.toString(),
                                        onValueChange = { numStr ->
                                            val n = numStr.toIntOrNull() ?: item.detectedEpisodeNumber
                                            editableItems[idx] = item.copy(detectedEpisodeNumber = n.coerceAtLeast(1))
                                        },
                                        label = { Text("رقم ح") },
                                        colors = abotalalLightFieldColors(),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            item.apkMetadata?.let { apk ->
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "APK: ${apk.packageName} • v${apk.versionName} (${apk.versionCode})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSuccess
                                )
                            }
                        }
                    }
                } else if (!isScanning) {
                    item {
                        EmptySectionCard(
                            icon = Icons.Default.FolderOpen,
                            title = "اختر مجلداً لبدء الفحص",
                            subtitle = "يدعم الفيديو والصوتيات والكتب PDF وتطبيقات APK وقوائم البث M3U"
                        )
                    }
                }
            }
        }
    }
}
