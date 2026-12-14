package com.inputa.next.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.localized
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * P0 登录页。自用测试：直接登录 LingQ 官方账号，不走任何自建服务。
 * 密码只用于这一次 POST，不写日志、不落盘。
 */
@Composable
fun LoginScreen(
    state: LoginViewModel.State,
    onUsername: (String) -> Unit,
    onPassword: (String) -> Unit,
    onToken: (String) -> Unit,
    onTokenMode: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 内容自带底部留白，这里只让 Scaffold 负责状态栏与导航栏，
    // 避免和输入法 inset 叠两层。
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = LqSpace.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(56.dp))
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(LqColors.blueSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = LqIcons.Bot,
                    contentDescription = null,
                    tint = LqColors.green,
                    modifier = Modifier.size(32.dp),
                )
            }
            Spacer(Modifier.height(LqSpace.xl))
            Text(
                text = "InputA",
                color = LqColors.textStrong,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(LqSpace.xs))
            Text(
                text = "Sign in to your LingQ account",
                color = LqColors.muted,
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(LqSpace.xl))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                TabRow(
                    tabs = listOf(localized("Password"), localized("Token")),
                    selectedTabIndex = if (state.tokenMode) 1 else 0,
                    onTabSelected = { onTokenMode(it == 1) },
                    modifier = Modifier.width(224.dp),
                    minWidth = 100.dp,
                    maxWidth = 106.dp,
                    cornerRadius = LqRadius.control,
                )
            }
            Spacer(Modifier.height(LqSpace.xl))

            if (state.tokenMode) {
                LoginField(
                    value = state.token,
                    onValueChange = onToken,
                    label = "LingQ Token",
                    imeAction = ImeAction.Done,
                )
                Spacer(Modifier.height(LqSpace.md))
                Text(
                    text = "Open LingQ in a desktop browser → F12 → Network → any www.lingq.com/api request → " +
                        "copy everything after \"Authorization: Token\" in the request headers.",
                    color = LqColors.muted,
                    fontSize = 11.sp,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LoginField(
                    value = state.username,
                    onValueChange = onUsername,
                    label = "Username or email",
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                )
                Spacer(Modifier.height(LqSpace.lg))
                LoginField(
                    value = state.password,
                    onValueChange = onPassword,
                    label = "Password",
                    password = true,
                    imeAction = ImeAction.Done,
                )
            }

            state.error?.let {
                Spacer(Modifier.height(LqSpace.md))
                Text(
                    text = it,
                    color = LqColors.red,
                    fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(LqSpace.xxl))
            PrimaryButton(
                label = when {
                    state.loading -> "Signing in…"
                    state.tokenMode -> "Sign in with token"
                    else -> "Sign in"
                },
                onClick = onSubmit,
                enabled = !state.loading,
            )
            Spacer(Modifier.height(LqSpace.lg))
            Text(
                text = "For personal testing only. Connects directly to LingQ; your password is never stored.",
                color = LqColors.muted,
                fontSize = 11.sp,
            )
            Spacer(Modifier.weight(1f))
        }
    }
}

/** Miuix TextField 的登录字段：圆角输入框 + 标签占位。 */
@Composable
private fun LoginField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = localized(label),
        useLabelAsPlaceholder = false,
        singleLine = true,
        cornerRadius = LqRadius.control,
        textStyle = MiuixTheme.textStyles.main,
        visualTransformation = if (password) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        colors = TextFieldDefaults.textFieldColors(
            backgroundColor = LqColors.surface,
            labelColor = LqColors.muted,
            borderColor = LqColors.blue,
        ),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (password) KeyboardType.Password else keyboardType,
            imeAction = imeAction,
        ),
    )
}
