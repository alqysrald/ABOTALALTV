package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.db.SubscriptionCodeEntity
import com.example.data.db.ViewerEntity
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.util.formatTimestamp
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Composable
fun SubscriptionsAndAccountsScreen(
    codes: List<SubscriptionCodeEntity>,
    viewers: List<ViewerEntity>,
    categories: List<CategoryEntity> = emptyList(),
    onGenerateCodes: (count: Int, prefix: String, label: String, durationMinutes: Long, maxUses: Int) -> Unit,
    onToggleCode: (SubscriptionCodeEntity) -> Unit,
    onDeleteCode: (SubscriptionCodeEntity) -> Unit,
    onCreateOrUpdateViewerAccount: (
        existingId: Long,
        displayName: String,
        phoneNumber: String,
        password: String,
        subscriptionType: String,
        durationMinutes: Long,
        canDownloadApps: Boolean,
        canDownloadBooks: Boolean,
        isAllowed: Boolean
    ) -> Unit,
    onApprovePendingViewer: (
        viewer: ViewerEntity,
        subscriptionType: String,
        durationMinutes: Long,
        canDownloadApps: Boolean,
        canDownloadBooks: Boolean,
        blockedCategoryIdsJson: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    onRejectPendingViewer: (ViewerEntity) -> Unit = {},
    onExtendViewerSubscription: (ViewerEntity, Long) -> Unit,
    onSendExpiryAlert: (ViewerEntity) -> Unit,
    onDeleteViewer: (ViewerEntity) -> Unit,
    onCopyCode: (String) -> Unit,
    onBack: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val pendingViewers = remember(viewers) { viewers.filter { it.approvalStatus == "PENDING" } }
    var activeTab by remember { mutableIntStateOf(if (pendingViewers.isNotEmpty()) 2 else 0) } // 0=الأكواد, 1=الحسابات, 2=طلبات الاشتراك
    var showGenerateDialog by remember { mutableStateOf(false) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var editingViewer by remember { mutableStateOf<ViewerEntity?>(null) }
    var approvingViewer by remember { mutableStateOf<ViewerEntity?>(null) }

    LightLoungeBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            AbotalalWaveHeader(
                title = "الاشتراكات والأكواد والحسابات",
                subtitle = "إدارة أكواد المحتوى المدفوع وحسابات العملاء بالمدة",
                onBack = onBack,
                actions = {
                    Button(
                        onClick = {
                            if (activeTab == 0) showGenerateDialog = true
                            else {
                                editingViewer = null
                                showAccountDialog = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("subs_add_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (activeTab == 0) "توليد كود" else "إنشاء حساب", fontWeight = FontWeight.Black)
                    }
                }
            )

            TabRow(selectedTabIndex = activeTab, containerColor = IceCardSurface, contentColor = RoyalBlueDeep) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("الأكواد (${codes.size})", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("tab_subscription_codes")
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("الحسابات (${viewers.count { it.phoneNumber.isNotBlank() && it.approvalStatus == "APPROVED" }})", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("tab_viewer_accounts")
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = {
                        Text(
                            "الطلبات (${pendingViewers.size})",
                            fontWeight = FontWeight.Black,
                            color = if (pendingViewers.isNotEmpty()) CinemaRed else RoyalBlueDeep
                        )
                    },
                    modifier = Modifier.testTag("tab_pending_requests")
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeTab == 0) {
                    if (codes.isEmpty()) {
                        item {
                            EmptySectionCard(
                                icon = Icons.Default.ConfirmationNumber,
                                title = "لا توجد أكواد اشتراك بعد",
                                subtitle = "ولّد أكواد تفعيل بمدة محددة ليفتح المشاهدون المحتوى المدفوع",
                                actionLabel = "توليد أكواد جديدة",
                                onAction = { showGenerateDialog = true }
                            )
                        }
                    } else {
                        items(codes, key = { it.id }) { code ->
                            val isExhausted = code.usedCount >= code.maxUses
                            val isExpired = code.expiresAt > 0 && System.currentTimeMillis() > code.expiresAt
                            LightCleanCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = if (code.isActive && !isExhausted && !isExpired) RoyalBlue.copy(alpha = 0.4f) else CinemaRed.copy(alpha = 0.35f)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = code.code,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = RoyalBlueDeep,
                                                fontWeight = FontWeight.Black
                                            )
                                            StatusPillBadge(
                                                text = when {
                                                    !code.isActive -> "معطل"
                                                    isExpired -> "منتهي"
                                                    isExhausted -> "مستخدم بالكامل"
                                                    else -> "نشط"
                                                },
                                                bgColor = if (code.isActive && !isExhausted && !isExpired) EmeraldSuccess else CinemaRed
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "${code.label} • المدة: ${formatDurationMinutesArabic(code.durationMinutes)} • الاستخدام: ${code.usedCount}/${code.maxUses}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkMuted
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(code.code))
                                            onCopyCode(code.code)
                                        }
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "نسخ الكود", tint = RoyalBlue)
                                    }
                                    Switch(checked = code.isActive, onCheckedChange = { onToggleCode(code) })
                                    IconButton(onClick = { onDeleteCode(code) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف الكود", tint = CinemaRed)
                                    }
                                }
                            }
                        }
                    }
                } else if (activeTab == 1) {
                    val accountViewers = viewers.filter { it.approvalStatus != "PENDING" }.sortedByDescending { it.phoneNumber.isNotBlank() }
                    if (accountViewers.isEmpty()) {
                        item {
                            EmptySectionCard(
                                icon = Icons.Default.ManageAccounts,
                                title = "لا توجد حسابات مشاهدين",
                                subtitle = "أنشئ حساباً برقم هاتف وكلمة مرور وحدد مدة الاشتراك وصلاحيات التحميل",
                                actionLabel = "إنشاء حساب مشاهد",
                                onAction = {
                                    editingViewer = null
                                    showAccountDialog = true
                                }
                            )
                        }
                    } else {
                        items(accountViewers, key = { it.id }) { viewer ->
                            val now = System.currentTimeMillis()
                            val hasExpiry = viewer.expiresAt > 0L
                            val expired = hasExpiry && now > viewer.expiresAt
                            val activePaid = viewer.subscriptionType == "PAID" && (!hasExpiry || !expired)
                            LightCleanCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = if (activePaid) RoyalGold.copy(alpha = 0.65f) else IceBorder
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = viewer.displayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = InkDark,
                                                fontWeight = FontWeight.Black,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            StatusPillBadge(
                                                text = when {
                                                    viewer.approvalStatus == "REJECTED" -> "مرفوض"
                                                    activePaid -> "مدفوع نشط"
                                                    expired -> "منتهي"
                                                    else -> "مجاني"
                                                },
                                                bgColor = when {
                                                    viewer.approvalStatus == "REJECTED" -> CinemaRed
                                                    activePaid -> EmeraldSuccess
                                                    expired -> CinemaRed
                                                    else -> RoyalBlue
                                                }
                                            )
                                        }
                                        val details = buildString {
                                            if (viewer.phoneNumber.isNotBlank()) append("هاتف: ${viewer.phoneNumber} • ")
                                            if (viewer.activatedCode.isNotBlank()) append("كود: ${viewer.activatedCode} • ")
                                            append(
                                                if (hasExpiry) "ينتهي: ${formatTimestamp(viewer.expiresAt)}"
                                                else "بدون انتهاء محدد"
                                            )
                                        }
                                        Text(details, style = MaterialTheme.typography.bodySmall, color = InkMuted)
                                        Text(
                                            text = "تحميل التطبيقات: ${if (viewer.canDownloadApps) "نعم" else "ممنوع"} | تحميل الكتب: ${if (viewer.canDownloadBooks) "نعم" else "ممنوع"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RoyalBlueDeep
                                        )
                                    }
                                    IconButton(onClick = {
                                        editingViewer = viewer
                                        showAccountDialog = true
                                    }) {
                                        Icon(Icons.Default.Edit, contentDescription = "تعديل الحساب", tint = RoyalBlue)
                                    }
                                    IconButton(onClick = { onDeleteViewer(viewer) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف الحساب", tint = CinemaRed)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { onExtendViewerSubscription(viewer, 7 * 1440L) },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("+7 أيام") }
                                    OutlinedButton(
                                        onClick = { onExtendViewerSubscription(viewer, 30 * 1440L) },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("+30 يوم") }
                                    Button(
                                        onClick = { onSendExpiryAlert(viewer) },
                                        colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                                        modifier = Modifier.weight(1.2f)
                                    ) { Text("تنبيه انتهاء", color = DeepNavyVoid, fontWeight = FontWeight.Bold, maxLines = 1) }
                                }
                            }
                        }
                    }
                } else {
                    if (pendingViewers.isEmpty()) {
                        item {
                            EmptySectionCard(
                                icon = Icons.Default.HowToReg,
                                title = "لا توجد طلبات اشتراك معلقة",
                                subtitle = "عندما يرسل مستخدم طلب اشتراك من تطبيق المشاهدين سيظهر هنا للموافقة وتحديد صلاحياته"
                            )
                        }
                    } else {
                        items(pendingViewers, key = { it.id }) { reqViewer ->
                            LightCleanCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = AmberWarning.copy(alpha = 0.75f)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(reqViewer.displayName, style = MaterialTheme.typography.titleMedium, color = InkDark, fontWeight = FontWeight.Black)
                                            StatusPillBadge(text = "قيد المراجعة", bgColor = AmberWarning)
                                        }
                                        Text("رقم الهاتف: ${reqViewer.phoneNumber}", style = MaterialTheme.typography.bodyMedium, color = RoyalBlueDeep, fontWeight = FontWeight.Bold)
                                        Text(
                                            "تاريخ الطلب: ${formatTimestamp(if (reqViewer.requestedAt > 0) reqViewer.requestedAt else reqViewer.firstSeenAt)} • IP: ${reqViewer.ipAddress.ifBlank { "-" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkMuted
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { approvingViewer = reqViewer },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                        modifier = Modifier.weight(1.5f)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("موافقة وتحديد الصلاحيات", fontWeight = FontWeight.Black)
                                    }
                                    OutlinedButton(
                                        onClick = { onRejectPendingViewer(reqViewer) },
                                        modifier = Modifier.weight(0.8f)
                                    ) {
                                        Text("رفض", color = CinemaRed, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGenerateDialog) {
        var prefix by remember { mutableStateOf("ABT") }
        var label by remember { mutableStateOf("باقة VIP") }
        var countText by remember { mutableStateOf("5") }
        var maxUsesText by remember { mutableStateOf("1") }
        var durationMinutes by remember { mutableLongStateOf(30L * 1440L) }
        var customMinutesText by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showGenerateDialog = false },
            containerColor = IceCardSurface,
            titleContentColor = InkDark,
            textContentColor = InkDark,
            title = { Text("توليد أكواد اشتراك جديدة", fontWeight = FontWeight.Black) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = prefix,
                            onValueChange = { prefix = it },
                            label = { Text("بادئة الكود") },
                            colors = abotalalLightFieldColors(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = countText,
                            onValueChange = { countText = it },
                            label = { Text("العدد (1-50)") },
                            colors = abotalalLightFieldColors(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("اسم الباقة / الوصف") },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = maxUsesText,
                        onValueChange = { maxUsesText = it },
                        label = { Text("أقصى عدد أجهزة لكل كود") },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("مدة الاشتراك عند التفعيل:", style = MaterialTheme.typography.labelMedium, color = InkDark, fontWeight = FontWeight.Bold)
                    val presets = listOf(
                        60L to "ساعة",
                        1440L to "يوم",
                        7L * 1440L to "أسبوع",
                        30L * 1440L to "شهر",
                        90L * 1440L to "3 أشهر"
                    )
                    presets.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { (mins, lbl) ->
                                FilterChip(
                                    selected = customMinutesText.isBlank() && durationMinutes == mins,
                                    onClick = { durationMinutes = mins; customMinutesText = "" },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customMinutesText,
                        onValueChange = { customMinutesText = it },
                        label = { Text("أو مدة مخصصة بالدقائق (اختياري)") },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalDuration = customMinutesText.toLongOrNull()?.takeIf { it > 0L } ?: durationMinutes
                        onGenerateCodes(
                            (countText.toIntOrNull() ?: 1).coerceIn(1, 50),
                            prefix.ifBlank { "ABT" },
                            label.ifBlank { "اشتراك مدفوع" },
                            finalDuration,
                            (maxUsesText.toIntOrNull() ?: 1).coerceIn(1, 1000)
                        )
                        showGenerateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("توليد الآن") }
            },
            dismissButton = { TextButton(onClick = { showGenerateDialog = false }) { Text("إلغاء") } }
        )
    }

    if (showAccountDialog) {
        var displayName by remember(editingViewer) { mutableStateOf(editingViewer?.displayName ?: "") }
        var phone by remember(editingViewer) { mutableStateOf(editingViewer?.phoneNumber ?: "") }
        var password by remember(editingViewer) { mutableStateOf("") }
        var subType by remember(editingViewer) { mutableStateOf(editingViewer?.subscriptionType ?: "PAID") }
        var durationDaysText by remember(editingViewer) { mutableStateOf("30") }
        var canDownloadApps by remember(editingViewer) { mutableStateOf(editingViewer?.canDownloadApps ?: true) }
        var canDownloadBooks by remember(editingViewer) { mutableStateOf(editingViewer?.canDownloadBooks ?: true) }
        var isAllowed by remember(editingViewer) { mutableStateOf(editingViewer?.isAllowed ?: true) }

        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            containerColor = IceCardSurface,
            titleContentColor = InkDark,
            textContentColor = InkDark,
            title = { Text(if (editingViewer == null) "إنشاء حساب مشاهد جديد" else "تعديل حساب: ${editingViewer?.displayName}", fontWeight = FontWeight.Black) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("الاسم الكامل *") },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_name_input")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("رقم الهاتف / اسم الدخول *") },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_phone_input")
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(if (editingViewer == null) "كلمة المرور *" else "كلمة مرور جديدة (اتركه فارغاً للإبقاء)") },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_password_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = subType == "PAID", onClick = { subType = "PAID" }, label = { Text("مدفوع VIP") })
                        FilterChip(selected = subType == "FREE", onClick = { subType = "FREE" }, label = { Text("مجاني") })
                    }
                    OutlinedTextField(
                        value = durationDaysText,
                        onValueChange = { durationDaysText = it },
                        label = { Text("مدة الاشتراك (أيام، 0 = غير محدد)") },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("السماح بتحميل التطبيقات", color = InkDark)
                        Switch(checked = canDownloadApps, onCheckedChange = { canDownloadApps = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("السماح بتحميل الكتب", color = InkDark)
                        Switch(checked = canDownloadBooks, onCheckedChange = { canDownloadBooks = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("تفعيل الحساب", color = InkDark)
                        Switch(checked = isAllowed, onCheckedChange = { isAllowed = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val days = durationDaysText.toLongOrNull() ?: 0L
                        onCreateOrUpdateViewerAccount(
                            editingViewer?.id ?: 0L,
                            displayName.ifBlank { "مشاهد" },
                            phone,
                            password,
                            subType,
                            days * 1440L,
                            canDownloadApps,
                            canDownloadBooks,
                            isAllowed
                        )
                        showAccountDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                    modifier = Modifier.testTag("save_viewer_account_btn")
                ) { Text("حفظ الحساب") }
            },
            dismissButton = { TextButton(onClick = { showAccountDialog = false }) { Text("إلغاء") } }
        )
    }

    approvingViewer?.let { pending ->
        var subType by remember(pending) { mutableStateOf("PAID") }
        var durationDaysText by remember(pending) { mutableStateOf("30") }
        var canDownloadApps by remember(pending) { mutableStateOf(true) }
        var canDownloadBooks by remember(pending) { mutableStateOf(true) }
        val blockedCats = remember(pending) { mutableStateListOf<Long>() }

        AlertDialog(
            onDismissRequest = { approvingViewer = null },
            containerColor = IceCardSurface,
            titleContentColor = InkDark,
            textContentColor = InkDark,
            title = { Text("اعتماد المشترك: ${pending.displayName}", fontWeight = FontWeight.Black) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("رقم الهاتف: ${pending.phoneNumber}", color = RoyalBlueDeep, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = subType == "PAID", onClick = { subType = "PAID" }, label = { Text("مدفوع VIP") })
                        FilterChip(selected = subType == "FREE", onClick = { subType = "FREE" }, label = { Text("مجاني") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("7" to "أسبوع", "30" to "شهر", "90" to "3 أشهر", "0" to "مفتوح").forEach { (d, lbl) ->
                            FilterChip(selected = durationDaysText == d, onClick = { durationDaysText = d }, label = { Text(lbl) })
                        }
                    }
                    OutlinedTextField(
                        value = durationDaysText,
                        onValueChange = { durationDaysText = it },
                        label = { Text("مدة الصلاحية بالأيام (0 = مفتوح)") },
                        colors = abotalalLightFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("السماح بتحميل التطبيقات", color = InkDark)
                        Switch(checked = canDownloadApps, onCheckedChange = { canDownloadApps = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("السماح بتحميل الكتب", color = InkDark)
                        Switch(checked = canDownloadBooks, onCheckedChange = { canDownloadBooks = it })
                    }
                    if (categories.isNotEmpty()) {
                        HorizontalDivider(color = IceBorder)
                        Text("الأقسام المسموح بها:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = RoyalBlueDeep)
                        categories.forEach { cat ->
                            val isAllowedCat = cat.id !in blockedCats
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = isAllowedCat,
                                    onCheckedChange = { checked ->
                                        if (checked) blockedCats.remove(cat.id) else if (cat.id !in blockedCats) blockedCats.add(cat.id)
                                    }
                                )
                                Text(cat.title, color = InkDark, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val days = durationDaysText.toLongOrNull() ?: 30L
                        onApprovePendingViewer(
                            pending,
                            subType,
                            days * 1440L,
                            canDownloadApps,
                            canDownloadBooks,
                            Json.encodeToString(blockedCats.toList())
                        )
                        approvingViewer = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                ) { Text("تأكيد وتفعيل الاشتراك", fontWeight = FontWeight.Black) }
            },
            dismissButton = { TextButton(onClick = { approvingViewer = null }) { Text("إلغاء") } }
        )
    }
}

private fun formatDurationMinutesArabic(minutes: Long): String {
    return when {
        minutes <= 0L -> "مفتوحة"
        minutes < 60L -> "$minutes دقيقة"
        minutes < 1440L -> "${minutes / 60L} ساعة"
        else -> "${minutes / 1440L} يوم"
    }
}
