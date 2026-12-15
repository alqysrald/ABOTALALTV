package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.db.MediaFileEntity
import com.example.media.StorageStats
import com.example.media.StoredFileItem
import com.example.media.UploadProgressState
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.util.formatBytes

@Composable
fun FileManagerScreen(
    currentFolder: String,
    files: List<StoredFileItem>,
    orphanedFiles: List<StoredFileItem>,
    storageStats: StorageStats,
    activeUpload: UploadProgressState?,
    onOpenFolder: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameFile: (String, String) -> Unit,
    onMoveFile: (String, String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onScanOrphans: () -> Unit,
    onImportFile: (Uri, String, (MediaFileEntity) -> Unit) -> Unit,
    onCancelUpload: () -> Unit,
    onPlayVideo: (String, String) -> Unit,
    onBack: () -> Unit
) {
    var showNewFolder by remember { mutableStateOf(false) }
    var renamingItem by remember { mutableStateOf<StoredFileItem?>(null) }
    var movingItem by remember { mutableStateOf<StoredFileItem?>(null) }
    var showOrphansOnly by remember { mutableStateOf(false) }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onImportFile(it, currentFolder.ifBlank { "videos" }) {} }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onImportFile(it, currentFolder.ifBlank { "posters" }) {} }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onImportFile(it, currentFolder.ifBlank { "audio" }) {} }
    }
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onImportFile(it, currentFolder.ifBlank { "books" }) {} }
    }

    SectionGradientBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalScreenHeader(
                title = "مدير الملفات والتخزين",
                subtitle = if (currentFolder.isBlank()) "المجلد الرئيسي" else currentFolder,
                onBack = {
                    if (currentFolder.isNotBlank()) {
                        val parent = currentFolder.substringBeforeLast('/', "")
                        onOpenFolder(if (parent == currentFolder) "" else parent)
                    } else onBack()
                },
                actions = {
                    IconButton(onClick = { showNewFolder = true }) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = "مجلد جديد", tint = RoyalGold)
                    }
                    IconButton(onClick = {
                        onScanOrphans()
                        showOrphansOnly = !showOrphansOnly
                    }) {
                        Icon(Icons.Default.FindInPage, contentDescription = "فحص الملفات غير المرتبطة", tint = RoyalBlueBright)
                    }
                }
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    CinemaCard(modifier = Modifier.fillMaxWidth()) {
                        Text("مساحة التخزين", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                        Spacer(Modifier.height(6.dp))
                        val usedFraction = if (storageStats.totalDeviceBytes > 0) {
                            1f - (storageStats.freeDeviceBytes.toFloat() / storageStats.totalDeviceBytes.toFloat())
                        } else 0f
                        LinearProgressIndicator(progress = { usedFraction.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = RoyalBlueBright)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "المتاح على الهاتف: ${formatBytes(storageStats.freeDeviceBytes)} | ملفات الاستراحة: ${formatBytes(storageStats.usedByLoungeBytes)} (${storageStats.fileCount} ملف)",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver
                        )
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { videoPicker.launch(arrayOf("video/*")) }, modifier = Modifier.weight(1f)) { Text("رفع فيديو") }
                        OutlinedButton(onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) { Text("رفع صورة") }
                        OutlinedButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }, modifier = Modifier.weight(1f)) { Text("صوت") }
                        OutlinedButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }, modifier = Modifier.weight(1f)) { Text("PDF") }
                    }
                }

                if (activeUpload != null) {
                    item { UploadProgressCard(activeUpload, onCancelUpload) }
                }

                if (showOrphansOnly) {
                    item {
                        CinemaCard(modifier = Modifier.fillMaxWidth(), borderColor = AmberWarning) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("الملفات غير المرتبطة بمحتوى (${orphanedFiles.size})", color = AmberWarning, style = MaterialTheme.typography.titleSmall)
                                TextButton(onClick = { showOrphansOnly = false }) { Text("عرض الكل") }
                            }
                        }
                    }
                }

                val displayList = if (showOrphansOnly) orphanedFiles else files
                if (displayList.isEmpty()) {
                    item { EmptySectionCard(Icons.Default.FolderOpen, "لا توجد ملفات هنا", "اختر ملفات من الهاتف لرفعها عبر Storage Access Framework") }
                } else {
                    items(displayList, key = { it.relativePath }) { item ->
                        CinemaCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = if (item.isDirectory) { { onOpenFolder(item.relativePath) } } else if (item.mediaType == "VIDEO" || item.mediaType == "AUDIO") { { onPlayVideo(item.name, item.relativePath) } } else null
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = when {
                                        item.isDirectory -> Icons.Default.Folder
                                        item.mediaType == "VIDEO" -> Icons.Default.VideoFile
                                        item.mediaType == "IMAGE" -> Icons.Default.Image
                                        item.mediaType == "AUDIO" -> Icons.Default.AudioFile
                                        else -> Icons.Default.InsertDriveFile
                                    },
                                    contentDescription = item.name,
                                    tint = if (item.isDirectory) RoyalGold else RoyalBlueBright
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall, color = CrispWhite)
                                    Text(
                                        text = "${formatBytes(item.sizeBytes)} ${if (item.isOrphaned) "• غير مرتبط بمحتوى" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (item.isOrphaned) AmberWarning else SoftSilver
                                    )
                                }
                                if (!item.isDirectory) {
                                    IconButton(onClick = { movingItem = item }) {
                                        Icon(Icons.Default.DriveFileMove, contentDescription = "نقل", tint = SoftSilver)
                                    }
                                    IconButton(onClick = { renamingItem = item }) {
                                        Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "إعادة تسمية", tint = RoyalBlueBright)
                                    }
                                }
                                IconButton(onClick = { onDeleteFile(item.relativePath) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف", tint = CinemaRedSoft)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFolder) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolder = false },
            containerColor = DeepNavyCard,
            titleContentColor = CrispWhite,
            textContentColor = SoftSilver,
            title = { Text("إنشاء مجلد جديد") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم المجلد") }, colors = abotalalDarkFieldColors()) },
            confirmButton = { Button(onClick = { onCreateFolder(name); showNewFolder = false }) { Text("إنشاء") } },
            dismissButton = { TextButton(onClick = { showNewFolder = false }) { Text("إلغاء") } }
        )
    }

    renamingItem?.let { item ->
        var newName by remember { mutableStateOf(item.name) }
        AlertDialog(
            onDismissRequest = { renamingItem = null },
            containerColor = DeepNavyCard,
            titleContentColor = CrispWhite,
            textContentColor = SoftSilver,
            title = { Text("إعادة تسمية الملف") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("الاسم الجديد") }, colors = abotalalDarkFieldColors()) },
            confirmButton = { Button(onClick = { onRenameFile(item.relativePath, newName); renamingItem = null }) { Text("حفظ") } },
            dismissButton = { TextButton(onClick = { renamingItem = null }) { Text("إلغاء") } }
        )
    }

    movingItem?.let { item ->
        val folders = listOf("videos", "posters", "audio", "books", "apks", "subtitles")
        AlertDialog(
            onDismissRequest = { movingItem = null },
            containerColor = DeepNavyCard,
            titleContentColor = CrispWhite,
            textContentColor = SoftSilver,
            title = { Text("نقل ${item.name} إلى:") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    folders.forEach { folder ->
                        OutlinedButton(
                            onClick = { onMoveFile(item.relativePath, folder); movingItem = null },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(folder, color = CrispWhite) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { movingItem = null }) { Text("إلغاء") } }
        )
    }
}
