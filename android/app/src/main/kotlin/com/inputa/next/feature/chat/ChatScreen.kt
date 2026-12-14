package com.inputa.next.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.localized
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 狐狸聊天：使用用户自己配置的 OpenAI 兼容接口，不再走 LingQ Lynx。 */
@Composable
fun ChatScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    openSetup: Boolean = false,
    viewModel: ChatViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    // 从「AI 设置」「Open AI settings」这类入口进来时，直接把配置面板打开，
    // 否则用户会落在一个空聊天页上，找不到刚才点的设置。
    LaunchedEffect(openSetup) {
        if (openSetup) viewModel.openSetup()
    }

    LaunchedEffect(state.messages.size, state.sending) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        // 内容自己处理导航栏与输入法留白，这里只吃顶栏高度。
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            SmallTopAppBar(
                title = localized("AI Tutor"),
                subtitle = if (state.configured) state.model else localized("Connect your own AI endpoint"),
                color = LqColors.bg,
                titleColor = LqColors.textStrong,
                subtitleColor = LqColors.muted,
                navigationIcon = {
                    TopBarIcon(
                        icon = LqIcons.ArrowLeft,
                        contentDescription = "Back",
                        onClick = onBack,
                    )
                },
                actions = {
                    TopBarIcon(
                        icon = LqIcons.Settings,
                        contentDescription = "AI settings",
                        onClick = viewModel::openSetup,
                    )
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (state.messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LqSpace.xl, vertical = LqSpace.lg),
                ) {
                    Text(
                        text = "Ask your AI anything about your target language.",
                        color = LqColors.text,
                        fontSize = 15.sp,
                    )
                    Spacer(Modifier.height(LqSpace.md))
                    Suggestion("Explain a sentence from my lesson") { viewModel.send(it) }
                    Suggestion("Give me three example sentences") { viewModel.send(it) }
                    Suggestion("Correct my writing") { viewModel.send(it) }
                    Suggestion("Quiz me on my Inputa words") { viewModel.send(it) }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = LqSpace.xl, vertical = LqSpace.md),
                verticalArrangement = Arrangement.spacedBy(LqSpace.sm),
            ) {
                items(state.messages, key = { it.id }) { message ->
                    MessageBubble(message)
                }
                if (state.error != null) {
                    item {
                        Text(
                            text = state.error.orEmpty(),
                            color = LqColors.red,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = LqSpace.sm),
                        )
                    }
                }
            }

            Composer(
                value = state.input,
                sending = state.sending,
                onValueChange = viewModel::setInput,
                onSend = { viewModel.send() },
            )
        }
    }

    if (state.showSetup) {
        AiSetupSheet(
            state = state,
            onBaseUrl = viewModel::setBaseUrl,
            onApiKey = viewModel::setApiKey,
            onModel = viewModel::setModel,
            onSave = viewModel::saveConfig,
            onCancel = viewModel::closeSetup,
        )
    }
}

@Composable
private fun TopBarIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        backgroundColor = Color.Transparent,
        cornerRadius = 20.dp,
        minWidth = 40.dp,
        minHeight = 40.dp,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = localized(contentDescription),
            tint = LqColors.text,
            modifier = Modifier.size(19.dp),
        )
    }
}

/** AI 配置面板：Miuix 底部面板，字段与提示语保持原样。 */
@Composable
private fun AiSetupSheet(
    state: ChatViewModel.State,
    onBaseUrl: (String) -> Unit,
    onApiKey: (String) -> Unit,
    onModel: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    OverlayBottomSheet(
        show = true,
        title = localized("Connect your AI"),
        backgroundColor = LqColors.surface,
        onDismissRequest = onCancel,
        endAction = {
            IconButton(
                onClick = onCancel,
                backgroundColor = Color.Transparent,
                cornerRadius = 16.dp,
                minWidth = 32.dp,
                minHeight = 32.dp,
            ) {
                Icon(
                    LqIcons.X,
                    contentDescription = localized("Close"),
                    tint = LqColors.muted,
                    modifier = Modifier.size(15.dp),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = "Works with any OpenAI-compatible /chat/completions endpoint: OpenAI, DeepSeek, Ollama and one-api are all supported.",
                color = LqColors.muted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(LqSpace.lg))
            AiField(
                label = "Base URL",
                value = state.baseUrl,
                onValueChange = onBaseUrl,
                keyboardType = KeyboardType.Uri,
            )
            Spacer(Modifier.height(LqSpace.md))
            AiField(
                label = "API Key",
                value = state.apiKey,
                onValueChange = onApiKey,
                password = true,
            )
            Spacer(Modifier.height(LqSpace.md))
            AiField(
                label = "Model",
                value = state.model,
                onValueChange = onModel,
            )
            state.error?.let {
                Spacer(Modifier.height(LqSpace.md))
                Text(it, color = LqColors.red, fontSize = 12.sp)
            }
            Spacer(Modifier.height(LqSpace.xl))
            PrimaryButton(label = "Save AI settings", onClick = onSave)
            if (state.configured) {
                Spacer(Modifier.height(LqSpace.sm))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(
                        text = localized("Cancel"),
                        onClick = onCancel,
                    )
                }
            }
        }
    }
}

@Composable
private fun AiField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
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
            labelColor = LqColors.faint,
            borderColor = LqColors.blue,
        ),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (password) KeyboardType.Password else keyboardType,
            imeAction = ImeAction.Next,
        ),
    )
}

@Composable
private fun Suggestion(text: String, onClick: (String) -> Unit) {
    Card(
        onClick = { onClick(text) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        cornerRadius = LqRadius.control,
        insideMargin = PaddingValues(horizontal = LqSpace.lg, vertical = LqSpace.md),
        colors = CardDefaults.defaultColors(color = LqColors.surface),
    ) {
        Text(text, color = LqColors.text, fontSize = 13.sp)
    }
}

@Composable
private fun MessageBubble(message: ChatViewModel.Message) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (message.fromUser) 18.dp else 4.dp,
                        bottomEnd = if (message.fromUser) 4.dp else 18.dp,
                    ),
                )
                .background(if (message.fromUser) LqColors.blueStrong else LqColors.surface)
                .padding(horizontal = LqSpace.md, vertical = LqSpace.sm),
        ) {
            RawText(
                text = message.text.ifBlank { if (message.fromUser) "" else "…" },
                color = if (message.fromUser) Color.White else LqColors.text,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }
    }
}

/** 输入区：Miuix 胶囊输入框 + 发送按钮。 */
@Composable
private fun Composer(
    value: String,
    sending: Boolean,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    val canSend = value.isNotBlank() && !sending
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = LqSpace.lg, vertical = LqSpace.sm),
        verticalAlignment = Alignment.Bottom,
    ) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            label = localized("Chat with your AI…"),
            useLabelAsPlaceholder = true,
            singleLine = false,
            maxLines = 4,
            cornerRadius = LqRadius.pill,
            textStyle = MiuixTheme.textStyles.main,
            colors = TextFieldDefaults.textFieldColors(
                backgroundColor = LqColors.surface,
                labelColor = LqColors.muted,
                borderColor = LqColors.blue,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
        )
        Spacer(Modifier.width(LqSpace.sm))
        IconButton(
            onClick = onSend,
            enabled = canSend,
            backgroundColor = if (canSend) LqColors.blueStrong else LqColors.surfaceHigh,
            cornerRadius = 22.dp,
            minWidth = 44.dp,
            minHeight = 44.dp,
        ) {
            Icon(
                imageVector = LqIcons.ArrowRight,
                contentDescription = localized("Send"),
                tint = if (canSend) Color.White else LqColors.faint,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}
