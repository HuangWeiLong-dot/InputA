package com.inputa.next.feature.reader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inputa.next.core.design.LqChip
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqLoading
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.SecondaryButton
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.translate
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet

private val AiLanguageOptions = listOf(
    "zh" to "中文",
    "en" to "English",
    "ja" to "日本語",
    "ko" to "한국어",
)

private val AiSectionRegex = Regex(
    "\\[(MEANING|GRAMMAR|USAGE|EXAMPLES)\\]",
    RegexOption.IGNORE_CASE,
)

/** AI 单词精讲面板：语言选择、本地缓存、分区块展示、重新生成。 */
@Composable
internal fun AiWordSheet(
    state: ReaderViewModel.AiWordState,
    onSelectLanguage: (String) -> Unit,
    onDefinitionOnly: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onClose: () -> Unit,
    onOpenAiSettings: () -> Unit,
) {
    // 面板恒为打开态，返回键在这里拦下，避免命中 Activity 的全局返回。
    BackHandler(onBack = onClose)
    val language = LocalAppLanguage.current
    OverlayBottomSheet(
        show = true,
        title = language.translate("AI explanation"),
        backgroundColor = LqColors.surface,
        onDismissRequest = onClose,
        endAction = {
            IconButton(
                onClick = onClose,
                backgroundColor = Color.Transparent,
                cornerRadius = 16.dp,
                minWidth = 32.dp,
                minHeight = 32.dp,
            ) {
                Icon(LqIcons.X, contentDescription = "Close", tint = LqColors.muted, modifier = Modifier.size(15.dp))
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            RawText(
                text = state.word,
                color = LqColors.blue,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(LqSpace.md))
            Text("Explanation language", color = LqColors.muted, fontSize = 11.sp)
            Spacer(Modifier.height(LqSpace.sm))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
                items(AiLanguageOptions.size) { index ->
                    val (code, label) = AiLanguageOptions[index]
                    LqChip(
                        label = label,
                        selected = state.outputLanguage == code,
                        onClick = { onSelectLanguage(code) },
                    )
                }
            }
            Spacer(Modifier.height(LqSpace.md))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Definition only", color = LqColors.text, fontSize = 13.sp)
                    Text(
                        "Ask for the meaning alone instead of grammar, usage and examples.",
                        color = LqColors.muted,
                        fontSize = 10.sp,
                    )
                }
                Spacer(Modifier.width(LqSpace.md))
                Switch(
                    checked = state.definitionOnly,
                    onCheckedChange = { onDefinitionOnly(it) },
                )
            }
            Spacer(Modifier.height(LqSpace.md))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(LqColors.border),
            )
            Spacer(Modifier.height(LqSpace.md))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                when {
                    state.loading && state.text == null -> LqLoading(label = "Generating…")

                    state.text != null -> {
                        val sections = remember(state.text) { parseAiSections(state.text) }
                        if (sections.isEmpty()) {
                            RawText(
                                text = state.text,
                                color = LqColors.text,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                            )
                        } else {
                            sections.forEach { (label, body) ->
                                AiSection(label = label, body = body)
                            }
                        }
                        if (state.loading) {
                            Spacer(Modifier.height(LqSpace.sm))
                            Text("Generating…", color = LqColors.muted, fontSize = 11.sp)
                        }
                        state.error?.let { error ->
                            Spacer(Modifier.height(LqSpace.sm))
                            Text(error, color = LqColors.red, fontSize = 11.sp)
                        }
                        if (state.fromCache) {
                            Spacer(Modifier.height(LqSpace.sm))
                            Text("Cached locally", color = LqColors.faint, fontSize = 10.sp)
                        }
                    }

                    state.error != null -> {
                        Text(state.error, color = LqColors.red, fontSize = 13.sp)
                        if (state.error == "AI is not configured") {
                            Spacer(Modifier.height(LqSpace.lg))
                            PrimaryButton(label = "Open AI settings", onClick = onOpenAiSettings)
                        }
                    }

                    else -> LqLoading(label = "Generating…")
                }
            }

            Spacer(Modifier.height(LqSpace.md))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                SecondaryButton(
                    label = "Regenerate",
                    onClick = onRefresh,
                    icon = LqIcons.Refresh,
                )
            }
        }
    }
}

@Composable
private fun AiSection(label: String, body: String) {
    Column(modifier = Modifier.padding(bottom = LqSpace.md)) {
        Text(
            text = label,
            color = LqColors.blue,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
        )
        Spacer(Modifier.height(4.dp))
        RawText(
            text = body,
            color = LqColors.text,
            fontSize = 14.sp,
            lineHeight = 21.sp,
        )
    }
}

private fun parseAiSections(raw: String): List<Pair<String, String>> {
    val matches = AiSectionRegex.findAll(raw).toList()
    if (matches.isEmpty()) return emptyList()
    return matches.mapIndexedNotNull { index, match ->
        val start = match.range.last + 1
        val end = matches.getOrNull(index + 1)?.range?.first ?: raw.length
        val body = raw.substring(start, end).trim()
        if (body.isEmpty()) {
            null
        } else {
            match.groupValues[1].lowercase().replaceFirstChar { it.uppercase() } to body
        }
    }
}
