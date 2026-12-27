package com.inputa.next.feature.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import com.inputa.next.R
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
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
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.SecondaryButton
import top.yukonga.miuix.kmp.basic.TextButton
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
    onRecent: () -> Unit,
    onForget: () -> Unit,
    onGuest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 430.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = LqSpace.xxl, vertical = LqSpace.xxxl),
                verticalArrangement = Arrangement.Center,
            ) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier.size(58.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .background(colorResource(R.color.ic_launcher_background)),
                    )
                    Spacer(Modifier.height(LqSpace.md))
                    Text("InputA", color = LqColors.textStrong, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(LqSpace.xl))
                state.recentUsername?.let { name ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = LqRadius.card,
                        colors = CardDefaults.defaultColors(color = LqColors.surface),
                        insideMargin = PaddingValues(LqSpace.lg),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Last account", color = LqColors.muted, fontSize = 12.sp)
                                RawText(name, color = LqColors.textStrong, fontWeight = FontWeight.Medium,
                                    fontSize = 16.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                            TextButton(text = localized("Forget"), onClick = onForget, enabled = !state.loading)
                        }
                        SecondaryButton(
                            label = "Sign in", onClick = onRecent, modifier = Modifier.fillMaxWidth(),
                            enabled = !state.loading,
                        )
                    }
                    Spacer(Modifier.height(LqSpace.xl))
                }
                Text("Sign in to your LingQ account", color = LqColors.textStrong, fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(LqSpace.lg))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = LqRadius.card,
                    colors = CardDefaults.defaultColors(color = LqColors.surface),
                    insideMargin = PaddingValues(LqSpace.lg),
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TabRow(
                            tabs = listOf(localized("Password"), localized("Token")),
                            selectedTabIndex = if (state.tokenMode) 1 else 0,
                            onTabSelected = { if (!state.loading) onTokenMode(it == 1) },
                            modifier = Modifier.fillMaxWidth(),
                            minWidth = 90.dp,
                            maxWidth = 180.dp,
                            cornerRadius = LqRadius.control,
                        )
                    }
                    Spacer(Modifier.height(LqSpace.xl))
                    if (state.tokenMode) {
                        LoginField(
                            value = state.token,
                            onValueChange = onToken,
                            label = "LingQ Token",
                            password = true,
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
                        loading = state.loading,
                    )
                }
                Spacer(Modifier.height(LqSpace.lg))
                SecondaryButton(
                    label = "Continue without signing in",
                    onClick = onGuest,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.loading,
                )
                Spacer(Modifier.height(LqSpace.lg))
                Text(
                    text = "For personal testing only. Connects directly to LingQ; your password is never stored.",
                    color = LqColors.muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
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
            backgroundColor = LqColors.surfaceHigh,
            labelColor = LqColors.muted,
            borderColor = LqColors.blue,
        ),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (password) KeyboardType.Password else keyboardType,
            imeAction = imeAction,
        ),
    )
}
