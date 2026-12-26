package com.abotalaltv.viewer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.abotalaltv.viewer.R
import com.abotalaltv.viewer.network.LoungeApiClient
import com.abotalaltv.viewer.theme.*
import com.abotalaltv.viewer.ui.components.ViewerGlassCard
import com.abotalaltv.viewer.ui.components.ViewerLuxuryBackground
import com.abotalaltv.viewer.ui.components.ViewerPillBadge
import com.abotalaltv.viewer.ui.components.ViewerTopWaveHeader
import com.abotalaltv.viewer.ui.components.viewerDarkFieldColors
import com.abotalaltv.viewer.viewmodel.ViewerUiState

@Composable
fun SplashDiscoveryScreen(
    uiState: ViewerUiState,
    onManualSetupClick: () -> Unit
) {
    val pulse = rememberInfiniteTransition(label = "splash_pulse")
    val scale by pulse.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_scale"
    )

    ViewerLuxuryBackground {
        Image(
            painter = painterResource(id = R.drawable.img_viewer_portal_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.24f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            DeepNavyVoid.copy(alpha = 0.72f),
                            RoyalBlueDeep.copy(alpha = 0.55f),
                            DeepNavyVoid.copy(alpha = 0.95f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(12.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .scale(scale)
                        .size(138.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .border(2.5.dp, RoyalGoldBright, RoundedCornerShape(32.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_viewer_launcher_art),
                        contentDescription = "شعار ABOTALAL TV",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(Modifier.height(22.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "ABOTALAL ",
                        style = MaterialTheme.typography.displayLarge,
                        color = CrispWhite,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "TV",
                        style = MaterialTheme.typography.displayLarge,
                        color = CinemaRed,
                        fontWeight = FontWeight.Black
                    )
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "بوابة المشاهدين الذكية للاستراحة الترفيهية",
                    style = MaterialTheme.typography.titleMedium,
                    color = RoyalGoldBright,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(30.dp))

                ViewerGlassCard(
                    borderColor = RoyalBlueBright.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = RoyalGoldBright,
                            trackColor = DeepNavyElevated,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = uiState.discoveryStatusText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrispWhite,
                            textAlign = TextAlign.Center
                        )
                        OutlinedButton(
                            onClick = onManualSetupClick,
                            border = BorderStroke(1.dp, RoyalGoldBright.copy(alpha = 0.7f)),
                            modifier = Modifier.testTag("splash_manual_setup_btn")
                        ) {
                            Icon(Icons.Default.WifiFind, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("إدخال رابط أو IP الاستراحة يدوياً", color = CrispWhite)
                        }
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                HorizontalDivider(color = RoyalGold.copy(alpha = 0.35f), modifier = Modifier.width(180.dp))
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "تطوير وبرمجة ابوطلال",
                    style = MaterialTheme.typography.titleMedium,
                    color = RoyalGoldBright,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "الإصدار المحلي 1.0 • اتصال مباشر عبر Wi-Fi",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftSilver
                )
            }
        }
    }
}

@Composable
fun ServerSetupScreen(
    uiState: ViewerUiState,
    onRetryAutoDiscovery: () -> Unit,
    onConnectManual: (String) -> Unit,
    onBackToPortalIfConnected: (() -> Unit)? = null
) {
    if (onBackToPortalIfConnected != null) {
        BackHandler(onBack = onBackToPortalIfConnected)
    }
    var ipInput by remember(uiState.baseUrl) {
        mutableStateOf(uiState.baseUrl.ifBlank { "192.168.43.1:8080" })
    }

    ViewerLuxuryBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            ViewerTopWaveHeader(
                title = "الربط مع خادم الاستراحة",
                subtitle = "الاكتشاف التلقائي أو الإدخال اليدوي",
                onBack = onBackToPortalIfConnected
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ViewerGlassCard(borderColor = RoyalBlueBright.copy(alpha = 0.7f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(RoyalBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Router, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(28.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("الاتصال التلقائي بالشبكة", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                            Text(
                                "عند تشغيل التطبيق الأصلي (ABOTALAL TV) على نفس شبكة Wi-Fi أو نقطة الاتصال، يتم اكتشافه تلقائياً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSilver
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onRetryAutoDiscovery,
                        enabled = !uiState.isSearchingServer,
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlueBright),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("retry_auto_discovery_btn")
                    ) {
                        if (uiState.isSearchingServer) {
                            CircularProgressIndicator(color = CrispWhite, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("جاري البحث في الشبكة...")
                        } else {
                            Icon(Icons.Default.WifiFind, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("بحث تلقائي عن الاستراحة الآن", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                ViewerGlassCard(borderColor = RoyalGold.copy(alpha = 0.6f)) {
                    Text(
                        text = "إدخال عنوان IP أو رابط الاستراحة يدوياً",
                        style = MaterialTheme.typography.titleMedium,
                        color = RoyalGoldBright,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "أدخل العنوان الظاهر في أعلى شاشة التطبيق الأصلي (مثال: 192.168.43.1:8080 أو http://192.168.1.15:8080)",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSilver
                    )
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = ipInput,
                        onValueChange = { ipInput = it },
                        label = { Text("عنوان الخادم (IP أو URL)") },
                        placeholder = { Text("192.168.43.1:8080", color = MutedSlate) },
                        leadingIcon = { Icon(Icons.Default.Link, contentDescription = null, tint = RoyalGoldBright) },
                        singleLine = true,
                        colors = viewerDarkFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("manual_server_input")
                    )

                    if (!uiState.manualServerError.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = CinemaRedDeep.copy(alpha = 0.3f),
                            border = BorderStroke(1.dp, CinemaRedSoft),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CinemaRedSoft, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(uiState.manualServerError, style = MaterialTheme.typography.bodySmall, color = CrispWhite)
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { onConnectManual(ipInput) },
                        enabled = !uiState.isSearchingServer && ipInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("connect_manual_server_btn")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CrispWhite)
                        Spacer(Modifier.width(8.dp))
                        Text("اتصال بالاستراحة", fontWeight = FontWeight.Black, fontSize = 15.sp)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "تطوير وبرمجة ابوطلال",
                    style = MaterialTheme.typography.labelLarge,
                    color = RoyalGoldBright,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun WelcomePortalScreen(
    uiState: ViewerUiState,
    onEnterLounge: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenSubscribe: () -> Unit,
    onChangeServer: () -> Unit
) {
    val ctx = LocalContext.current
    val logoUrl = remember(uiState.baseUrl, uiState.identity.logoPath) {
        LoungeApiClient.buildAssetUrl(uiState.baseUrl, uiState.identity.logoPath, uiState.viewer?.sessionToken.orEmpty())
    }
    val bgUrl = remember(uiState.baseUrl, uiState.identity.backgroundImagePath) {
        LoungeApiClient.buildAssetUrl(uiState.baseUrl, uiState.identity.backgroundImagePath, uiState.viewer?.sessionToken.orEmpty())
    }

    ViewerLuxuryBackground {
        Image(
            painter = painterResource(id = R.drawable.img_viewer_portal_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.32f)
        )
        if (bgUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(ctx).data(bgUrl).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.28f)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            RoyalBlueDeep.copy(alpha = 0.65f),
                            DeepNavyVoid.copy(alpha = 0.85f),
                            DeepNavyVoid.copy(alpha = 0.97f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top connection bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = DeepNavyCard.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(EmeraldSuccess))
                        Text(
                            text = "متصل: ${uiState.baseUrl.removePrefix("http://")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrispWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TextButton(
                    onClick = onChangeServer,
                    modifier = Modifier.testTag("portal_change_server_btn")
                ) {
                    Icon(Icons.Default.SettingsEthernet, contentDescription = null, tint = RoyalGoldBright, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تغيير الخادم", color = RoyalGoldBright, fontWeight = FontWeight.Bold)
                }
            }

            // Center Brand Showcase & 3 Luxury Portal Buttons
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(118.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .border(2.5.dp, Brush.linearGradient(listOf(RoyalGoldBright, CinemaRed, RoyalBlueBright)), RoundedCornerShape(28.dp))
                        .background(DeepNavyCard)
                ) {
                    if (logoUrl.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(ctx).data(logoUrl).crossfade(true).build(),
                            contentDescription = uiState.loungeName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.ic_viewer_launcher_art),
                            contentDescription = uiState.loungeName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                val vc = uiState.viewerControl
                Text(
                    text = vc.portalWelcomeTitle.ifBlank { uiState.identity.loungeName.ifBlank { uiState.loungeName } },
                    style = MaterialTheme.typography.displayMedium,
                    color = CrispWhite,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = vc.portalWelcomeSubtitle.ifBlank { uiState.identity.welcomePhrase.ifBlank { "أهلاً بكم في استراحة ABOTALAL TV" } },
                    style = MaterialTheme.typography.bodyMedium,
                    color = RoyalGoldBright,
                    textAlign = TextAlign.Center
                )

                if (uiState.viewer != null && uiState.viewer.hasActivePaidSubscription) {
                    Spacer(Modifier.height(10.dp))
                    ViewerPillBadge(
                        text = "حساب مشترك نشط: ${uiState.viewer.displayName}",
                        bgColor = EmeraldSuccess.copy(alpha = 0.22f),
                        textColor = EmeraldSuccess
                    )
                }

                Spacer(Modifier.height(26.dp))

                val orderedKeys = remember(vc.portalButtonOrder) {
                    val base = vc.portalButtonOrder.filter { it in listOf("ENTER", "LOGIN", "REGISTER") }
                    val missing = listOf("ENTER", "LOGIN", "REGISTER").filterNot { it in base }
                    base + missing
                }

                orderedKeys.forEachIndexed { idx, key ->
                    val rendered = when (key) {
                        "ENTER" -> if (vc.showEnterLoungeBtn) {
                            LuxuryPortalButton(
                                title = vc.enterLoungeBtnLabel.ifBlank { "الدخول إلى الاستراحة" },
                                subtitle = "تصفح المسلسلات والأفلام والبث المباشر والمكتبة",
                                icon = Icons.Default.LiveTv,
                                gradient = Brush.horizontalGradient(listOf(RoyalBlueDeep, RoyalBlueBright)),
                                borderColor = RoyalGoldBright,
                                tag = "portal_enter_lounge_btn",
                                onClick = onEnterLounge
                            )
                            true
                        } else false
                        "LOGIN" -> if (vc.showLoginBtn) {
                            LuxuryPortalButton(
                                title = vc.loginBtnLabel.ifBlank { "دخول المشتركين" },
                                subtitle = "تسجيل الدخول برقم الهاتف وكلمة المرور",
                                icon = Icons.AutoMirrored.Filled.Login,
                                gradient = Brush.horizontalGradient(listOf(CinemaRedDeep, CinemaRed)),
                                borderColor = CrispWhite.copy(alpha = 0.55f),
                                tag = "portal_subscriber_login_btn",
                                onClick = onOpenLogin
                            )
                            true
                        } else false
                        "REGISTER" -> if (vc.showRegisterBtn) {
                            LuxuryPortalButton(
                                title = vc.registerBtnLabel.ifBlank { "الاشتراك في الاستراحة" },
                                subtitle = "إرسال طلب اشتراك جديد للإدارة وتفعيل الصلاحيات",
                                icon = Icons.Default.WorkspacePremium,
                                gradient = Brush.horizontalGradient(listOf(DeepNavyCard, DeepNavyElevated)),
                                borderColor = RoyalGold,
                                iconTint = RoyalGoldBright,
                                tag = "portal_subscribe_btn",
                                onClick = onOpenSubscribe
                            )
                            true
                        } else false
                        else -> false
                    }
                    if (rendered && idx < orderedKeys.lastIndex) {
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "تطوير وبرمجة ابوطلال",
                    style = MaterialTheme.typography.titleSmall,
                    color = RoyalGoldBright,
                    fontWeight = FontWeight.ExtraBold
                )
                if (uiState.identity.aboutText.isNotBlank()) {
                    Text(
                        text = uiState.identity.aboutText,
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftSilver,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LuxuryPortalButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: Brush,
    borderColor: Color,
    iconTint: Color = CrispWhite,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, borderColor),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth().testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CrispWhite.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(28.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispWhite,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = CrispWhite.copy(alpha = 0.86f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                tint = RoyalGoldBright
            )
        }
    }
}

@Composable
fun SubscriberLoginScreen(
    uiState: ViewerUiState,
    onLogin: (phone: String, password: String) -> Unit,
    onGoToRegister: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var phone by remember { mutableStateOf(uiState.viewer?.phoneNumber.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    ViewerLuxuryBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            ViewerTopWaveHeader(
                title = "دخول المشتركين",
                subtitle = uiState.loungeName,
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ViewerGlassCard(borderColor = RoyalBlueBright.copy(alpha = 0.7f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "تسجيل الدخول بحساب المشترك",
                            style = MaterialTheme.typography.titleLarge,
                            color = CrispWhite,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "أدخل رقم الهاتف وكلمة المرور المعتمدة من إدارة الاستراحة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver
                        )

                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("رقم الهاتف") },
                            leadingIcon = { Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = RoyalGoldBright) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            colors = viewerDarkFieldColors(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("login_phone_input")
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("كلمة المرور") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = RoyalGoldBright) },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "إظهار كلمة المرور",
                                        tint = SoftSilver
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            colors = viewerDarkFieldColors(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("login_password_input")
                        )

                        if (!uiState.authError.isNullOrBlank()) {
                            Surface(
                                color = CinemaRedDeep.copy(alpha = 0.3f),
                                border = BorderStroke(1.dp, CinemaRedSoft),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = RoyalGoldBright)
                                    Spacer(Modifier.width(8.dp))
                                    Text(uiState.authError, style = MaterialTheme.typography.bodySmall, color = CrispWhite)
                                }
                            }
                        }

                        Button(
                            onClick = { onLogin(phone, password) },
                            enabled = !uiState.authLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("login_submit_btn")
                        ) {
                            if (uiState.authLoading) {
                                CircularProgressIndicator(color = CrispWhite, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text("جاري التحقق...")
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("دخول إلى الاستراحة", fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }

                TextButton(
                    onClick = onGoToRegister,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("ليس لديك حساب بعد؟ اطلب الاشتراك الآن", color = RoyalGoldBright, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SubscriptionRegisterScreen(
    uiState: ViewerUiState,
    onRegister: (name: String, phone: String, password: String) -> Unit,
    onCheckApprovalNow: () -> Unit,
    onEnterLoungeAfterApproval: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val approvedNow = uiState.viewer?.approvalStatus == "APPROVED" &&
        !uiState.isPendingApproval &&
        uiState.viewer.phoneNumber.isNotBlank() &&
        uiState.pendingPhoneNumber == uiState.viewer.phoneNumber

    ViewerLuxuryBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            ViewerTopWaveHeader(
                title = "الاشتراك في الاستراحة",
                subtitle = uiState.loungeName,
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (approvedNow) {
                    ViewerGlassCard(borderColor = EmeraldSuccess) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.Verified, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(58.dp))
                            Text("تمت الموافقة وتفعيل اشتراكك!", style = MaterialTheme.typography.headlineMedium, color = CrispWhite, fontWeight = FontWeight.Black)
                            Text(
                                "أهلاً بك ${uiState.viewer?.displayName}، تم اعتماد صلاحياتك من إدارة الاستراحة بنجاح.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SoftSilver,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onEnterLoungeAfterApproval,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("approved_enter_lounge_btn")
                            ) {
                                Text("الدخول إلى الاستراحة الآن", color = DeepNavyVoid, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                } else if (uiState.isPendingApproval) {
                    ViewerGlassCard(borderColor = RoyalGoldBright) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(color = RoyalGoldBright, strokeWidth = 3.dp, modifier = Modifier.size(44.dp))
                            Text(
                                text = "بانتظار موافقة إدارة الاستراحة",
                                style = MaterialTheme.typography.titleLarge,
                                color = RoyalGoldBright,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = uiState.pendingApprovalMessage
                                    ?: "تم إرسال طلبك بنجاح! يقوم مدير الاستراحة الآن بمراجعة الطلب وتحديد مدة الاشتراك وصلاحيات الأقسام والتحميل.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrispWhite,
                                textAlign = TextAlign.Center
                            )
                            if (uiState.pendingPhoneNumber.isNotBlank()) {
                                ViewerPillBadge("رقم الهاتف المسجل: ${uiState.pendingPhoneNumber}", RoyalBlueDeep, RoyalGoldBright)
                            }
                            Button(
                                onClick = onCheckApprovalNow,
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlueBright),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("check_approval_now_btn")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("تحديث وفحص حالة الموافقة", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    ViewerGlassCard(borderColor = RoyalGold.copy(alpha = 0.7f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "طلب اشتراك جديد في الاستراحة",
                                style = MaterialTheme.typography.titleLarge,
                                color = CrispWhite,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "أدخل بياناتك لإرسال طلب اشتراك مباشر إلى لوحة تحكم إدارة ABOTALAL TV.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSilver
                            )

                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("الاسم الكامل") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = RoyalGoldBright) },
                                singleLine = true,
                                colors = viewerDarkFieldColors(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("register_name_input")
                            )

                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("رقم الهاتف") },
                                leadingIcon = { Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = RoyalGoldBright) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                colors = viewerDarkFieldColors(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("register_phone_input")
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("كلمة المرور") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = RoyalGoldBright) },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = "إظهار كلمة المرور",
                                            tint = SoftSilver
                                        )
                                    }
                                },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                colors = viewerDarkFieldColors(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("register_password_input")
                            )

                            if (!uiState.authError.isNullOrBlank()) {
                                Surface(
                                    color = CinemaRedDeep.copy(alpha = 0.3f),
                                    border = BorderStroke(1.dp, CinemaRedSoft),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CinemaRedSoft)
                                        Spacer(Modifier.width(8.dp))
                                        Text(uiState.authError, style = MaterialTheme.typography.bodySmall, color = CrispWhite)
                                    }
                                }
                            }

                            Button(
                                onClick = { onRegister(name, phone, password) },
                                enabled = !uiState.authLoading,
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("register_submit_btn")
                            ) {
                                if (uiState.authLoading) {
                                    CircularProgressIndicator(color = CrispWhite, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text("جاري إرسال الطلب...")
                                } else {
                                    Icon(Icons.Default.Send, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("إرسال طلب الاشتراك للإدارة", fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
