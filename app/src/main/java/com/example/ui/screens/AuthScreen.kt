package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.CinemaCard
import com.example.ui.components.SectionGradientBackground
import com.example.ui.components.abotalalDarkFieldColors
import com.example.ui.theme.*
import com.example.ui.viewmodel.AuthUiState

@Composable
fun AuthScreen(
    authState: AuthUiState,
    onSetupPassword: (String, String) -> Unit,
    onLogin: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }

    SectionGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_abotalal_logo),
                contentDescription = "شعار ABOTALAL TV",
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(24.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "ABOTALAL TV",
                style = MaterialTheme.typography.displayMedium,
                color = CrispWhite,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "مركز إدارة الاستراحة والخادم المحلي",
                style = MaterialTheme.typography.bodyMedium,
                color = RoyalGold
            )
            Spacer(modifier = Modifier.height(26.dp))

            CinemaCard(
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                borderColor = RoyalBlue.copy(alpha = 0.6f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (authState.isPasswordConfigured) Icons.Default.Lock else Icons.Default.Security,
                        contentDescription = null,
                        tint = RoyalGold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (authState.isPasswordConfigured) "تسجيل دخول الإدارة" else "تأمين لوحة التحكم لأول مرة",
                        style = MaterialTheme.typography.titleLarge,
                        color = CrispWhite
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (authState.isPasswordConfigured) {
                        "أدخل كلمة مرور المدير للوصول إلى الخادم وإدارة المحتوى والمشاهدين."
                    } else {
                        "قم بتعيين كلمة مرور قوية لحماية لوحة الإدارة ومنع وصول المتصفح إلى إعدادات الخادم."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSilver
                )
                Spacer(modifier = Modifier.height(18.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("كلمة المرور") },
                    singleLine = true,
                    colors = abotalalDarkFieldColors(),
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(
                                if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "إظهار كلمة المرور",
                                tint = SoftSilver
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_password_input")
                )

                if (!authState.isPasswordConfigured) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text("تأكيد كلمة المرور") },
                        singleLine = true,
                        colors = abotalalDarkFieldColors(),
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_confirm_input")
                    )
                }

                if (!authState.errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = authState.errorMessage,
                        color = CinemaRedSoft,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = {
                        if (authState.isPasswordConfigured) onLogin(password)
                        else onSetupPassword(password, confirmPassword)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("auth_submit_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) {
                    Text(
                        text = if (authState.isPasswordConfigured) "دخول إلى لوحة الإدارة" else "حفظ وتأمين اللوحة",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
