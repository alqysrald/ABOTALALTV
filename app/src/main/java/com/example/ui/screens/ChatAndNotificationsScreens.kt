package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.db.MessageEntity
import com.example.data.db.NotificationEntity
import com.example.data.db.ViewerEntity
import com.example.ui.components.AbotalalScreenHeader
import com.example.ui.components.CinemaCard
import com.example.ui.components.EmptySectionCard
import com.example.ui.components.SectionGradientBackground
import com.example.ui.components.abotalalDarkFieldColors
import com.example.ui.theme.*
import com.example.ui.util.formatTimestamp

@Composable
fun ChatCenterScreen(
    viewers: List<ViewerEntity>,
    messages: List<MessageEntity>,
    onSendDirect: (Long, String) -> Unit,
    onSendBroadcast: (String) -> Unit,
    onMarkRead: (Long) -> Unit,
    onDeleteConversation: (Long) -> Unit,
    onToggleChatBlock: (ViewerEntity) -> Unit,
    onBack: () -> Unit
) {
    var selectedViewerId by remember { mutableStateOf<Long?>(null) }
    var replyText by remember { mutableStateOf("") }
    var showBroadcastDialog by remember { mutableStateOf(false) }

    val selectedViewer = viewers.firstOrNull { it.id == selectedViewerId }

    SectionGradientBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalScreenHeader(
                title = if (selectedViewer == null) "مركز المحادثات المباشرة" else "محادثة: ${selectedViewer.displayName}",
                subtitle = if (selectedViewer == null) "اتصال WebSocket فوري عبر الشبكة المحلية" else selectedViewer.ipAddress,
                onBack = {
                    if (selectedViewerId != null) selectedViewerId = null else onBack()
                },
                actions = {
                    if (selectedViewerId == null) {
                        Button(
                            onClick = { showBroadcastDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalGold)
                        ) { Text("رسالة عامة", color = DeepNavyVoid) }
                    } else if (selectedViewer != null) {
                        IconButton(onClick = { onToggleChatBlock(selectedViewer) }) {
                            Icon(
                                if (selectedViewer.isChatBlocked) Icons.Default.VoiceOverOff else Icons.Default.Block,
                                contentDescription = "حظر الشات",
                                tint = CinemaRedSoft
                            )
                        }
                        IconButton(onClick = {
                            onDeleteConversation(selectedViewer.id)
                            selectedViewerId = null
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف المحادثة", tint = CinemaRedSoft)
                        }
                    }
                }
            )

            if (selectedViewerId == null) {
                val viewerIdsWithMsgs = messages.map { it.viewerId }.filter { it > 0L }.distinct()
                val conversationViewers = viewers.filter { it.id in viewerIdsWithMsgs || !it.isBlocked }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val broadcasts = messages.filter { it.isBroadcast }
                    if (broadcasts.isNotEmpty()) {
                        item {
                            CinemaCard(modifier = Modifier.fillMaxWidth(), borderColor = RoyalGold.copy(alpha = 0.5f)) {
                                Text("آخر رسالة إدارية عامة", style = MaterialTheme.typography.labelMedium, color = RoyalGold)
                                Text(broadcasts.last().body, style = MaterialTheme.typography.bodyMedium, color = CrispWhite)
                            }
                        }
                    }

                    if (conversationViewers.isEmpty()) {
                        item {
                            EmptySectionCard(Icons.AutoMirrored.Filled.Chat, "لا توجد محادثات نشطة", "عند مراسلة أي مشاهد من المتصفح ستظهر محادثته هنا فوراً")
                        }
                    } else {
                        items(conversationViewers, key = { it.id }) { v ->
                            val thread = messages.filter { it.viewerId == v.id }
                            val unread = thread.count { it.senderType == "VIEWER" && !it.isRead }
                            val lastMsg = thread.lastOrNull()
                            CinemaCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = if (unread > 0) RoyalGold else SubtleBorder,
                                onClick = {
                                    selectedViewerId = v.id
                                    onMarkRead(v.id)
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${v.displayName} (${v.ipAddress})", style = MaterialTheme.typography.titleSmall, color = CrispWhite)
                                        Text(lastMsg?.body ?: "بدء محادثة جديدة", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                                    }
                                    if (unread > 0) {
                                        Badge(containerColor = CinemaRed) { Text("$unread") }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val thread = messages.filter { it.viewerId == selectedViewerId || it.isBroadcast }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(thread, key = { it.id }) { m ->
                        val isAdmin = m.senderType == "ADMIN"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isAdmin) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                color = if (isAdmin) RoyalBlue else DeepNavyCard,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.widthIn(max = 300.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(m.senderName, style = MaterialTheme.typography.labelSmall, color = RoyalGold)
                                    Text(m.body, style = MaterialTheme.typography.bodyMedium, color = CrispWhite)
                                    Text(formatTimestamp(m.createdAt), style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = { Text("اكتب رداً فورياً...") },
                        colors = abotalalDarkFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            val target = selectedViewerId ?: return@IconButton
                            if (replyText.isNotBlank()) {
                                onSendDirect(target, replyText)
                                replyText = ""
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال", tint = RoyalGold)
                    }
                }
            }
        }
    }

    if (showBroadcastDialog) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBroadcastDialog = false },
            containerColor = DeepNavyCard,
            titleContentColor = CrispWhite,
            textContentColor = SoftSilver,
            title = { Text("رسالة إدارية عامة لجميع العملاء") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("نص الرسالة") }, colors = abotalalDarkFieldColors(), modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                Button(onClick = { onSendBroadcast(text); showBroadcastDialog = false }) { Text("إرسال للجميع") }
            },
            dismissButton = { TextButton(onClick = { showBroadcastDialog = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<NotificationEntity>,
    viewers: List<ViewerEntity>,
    categories: List<CategoryEntity>,
    onSendNotification: (NotificationEntity) -> Unit,
    onToggleNotification: (NotificationEntity) -> Unit,
    onDeleteNotification: (NotificationEntity) -> Unit,
    onBack: () -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }

    SectionGradientBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalScreenHeader(
                title = "إدارة الإشعارات المحلية",
                subtitle = "تصل فوراً عبر WebSocket أثناء التصفح والمشاهدة",
                onBack = onBack,
                actions = {
                    Button(
                        onClick = { showCreate = true },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold)
                    ) { Text("إشعار جديد", color = DeepNavyVoid) }
                }
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    CinemaCard(modifier = Modifier.fillMaxWidth(), borderColor = RoyalBlueBright.copy(alpha = 0.5f)) {
                        Text(
                            "تعمل الإشعارات عبر اتصال WebSocket المحلي داخل الشبكة بدون خدمات سحابية. قد تتوقف الإشعارات لدى العميل إذا أغلق المتصفح أو انقطع اتصاله بالشبكة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver
                        )
                    }
                }

                if (notifications.isEmpty()) {
                    item { EmptySectionCard(Icons.Default.Notifications, "لا توجد إشعارات مرسلة", "أرسل إشعار محتوى جديد أو صيانة أو مناسبة لجميع المتصلين") }
                } else {
                    items(notifications, key = { it.id }) { n ->
                        CinemaCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${n.title} (${n.type})", style = MaterialTheme.typography.titleSmall, color = CrispWhite)
                                    Text(n.body, style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                                    Text("المدة: ${n.displayDurationSec}ث • ${formatTimestamp(n.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                }
                                Switch(checked = n.isActive, onCheckedChange = { onToggleNotification(n) })
                                IconButton(onClick = { onDeleteNotification(n) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف", tint = CinemaRedSoft)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var selectedType by remember { mutableStateOf("NEW_CONTENT") }
        var colorHex by remember { mutableStateOf("#1E56D9") }
        var durationSec by remember { mutableStateOf("8") }
        var delayMinutes by remember { mutableStateOf("0") }
        var targetViewerId by remember { mutableStateOf<Long?>(null) }

        val types = listOf(
            "NEW_CONTENT" to "محتوى جديد",
            "NEW_SERIES" to "مسلسل جديد",
            "NEW_EPISODE" to "حلقة جديدة",
            "LIVE" to "بث مباشر",
            "MAINTENANCE" to "صيانة",
            "ANNOUNCEMENT" to "إعلان",
            "WELCOME" to "ترحيبي",
            "ADMIN_MESSAGE" to "رسالة إدارية",
            "OCCASION" to "مناسبات",
            "OFFER" to "عروض خاصة"
        )

        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = DeepNavyCard,
            titleContentColor = CrispWhite,
            textContentColor = SoftSilver,
            title = { Text("إنشاء وجدولة إشعار") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان الإشعار *") }, colors = abotalalDarkFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("نص الإشعار *") }, colors = abotalalDarkFieldColors(), modifier = Modifier.fillMaxWidth())
                    Text("النوع:", style = MaterialTheme.typography.labelMedium, color = RoyalGold)
                    types.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            pair.forEach { (k, label) ->
                                FilterChip(selected = selectedType == k, onClick = { selectedType = k }, label = { Text(label) })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = durationSec, onValueChange = { durationSec = it }, label = { Text("مدة العرض (ث)") }, colors = abotalalDarkFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = delayMinutes, onValueChange = { delayMinutes = it }, label = { Text("جدولة بعد (د)") }, colors = abotalalDarkFieldColors(), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("#1E56D9" to "أزرق ملكي", "#D4AF37" to "ذهبي", "#DC2626" to "أحمر").forEach { (hex, lbl) ->
                            FilterChip(selected = colorHex == hex, onClick = { colorHex = hex }, label = { Text(lbl) })
                        }
                    }
                    Text("المستهدف: ${if (targetViewerId == null) "جميع العملاء" else viewers.firstOrNull { it.id == targetViewerId }?.displayName ?: "مستخدم"}")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = targetViewerId == null, onClick = { targetViewerId = null }, label = { Text("الكل") })
                        viewers.take(3).forEach { v ->
                            FilterChip(selected = targetViewerId == v.id, onClick = { targetViewerId = v.id }, label = { Text(v.displayName) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isBlank() || body.isBlank()) return@Button
                    val delay = (delayMinutes.toLongOrNull() ?: 0L) * 60_000L
                    onSendNotification(
                        NotificationEntity(
                            type = selectedType,
                            title = title.trim(),
                            body = body.trim(),
                            targetViewerId = targetViewerId,
                            accentColorHex = colorHex,
                            displayDurationSec = durationSec.toIntOrNull() ?: 8,
                            scheduledAt = if (delay > 0) System.currentTimeMillis() + delay else 0L
                        )
                    )
                    showCreate = false
                }) { Text("إرسال") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("إلغاء") } }
        )
    }
}
