package com.inputa.next.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inputa.next.core.data.SpeechEngine
import com.inputa.next.core.design.AppLanguage
import com.inputa.next.core.design.LqChip
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqProgressBar
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.Text
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal fun formatGoal(value: Int): String = String.format("%,d", value)

internal fun reminderTimeLabel(hour: Int, minute: Int): String =
    String.format("%02d:%02d", hour, minute)

/** 释义语言选项：空串跟随界面语言。 */
internal val translationLanguageOptions: List<Pair<String, String>> = listOf(
    "" to "Auto",
    "zh" to "Chinese",
    "en" to "English",
    "ja" to "Japanese",
    "ko" to "Korean",
)

internal fun translationLanguageLabel(code: String): String =
    translationLanguageOptions.firstOrNull { it.first == code }?.second ?: "Auto"

/** 设置页所有底部面板共用的外壳：Miuix 底部面板 + 标题 + 关闭。 */
@Composable
fun SettingsSheetScaffold(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    OverlayBottomSheet(
        show = true,
        title = title,
        backgroundColor = LqColors.surface,
        onDismissRequest = onDismiss,
        endAction = {
            IconButton(
                onClick = onDismiss,
                backgroundColor = Color.Transparent,
                cornerRadius = 16.dp,
                minWidth = 32.dp,
                minHeight = 32.dp,
            ) {
                Icon(
                    LqIcons.X,
                    contentDescription = "Close",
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
            if (subtitle != null) {
                Text(text = subtitle, color = LqColors.muted, fontSize = 12.sp)
                Spacer(Modifier.height(LqSpace.lg))
            }
            content()
        }
    }
}

@Composable
private fun SheetSectionLabel(text: String) {
    Text(text, color = LqColors.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    Spacer(Modifier.height(LqSpace.sm))
}

@Composable
fun DailyGoalSheet(
    goal: Int,
    learnedToday: Int,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsSheetScaffold(
        title = "Daily Goal",
        subtitle = "How many words you aim to learn each day",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = LqSpace.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SheetStepButton("-", onDecrease)
                Spacer(Modifier.width(LqSpace.xl))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatGoal(goal),
                        color = LqColors.textStrong,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text("words per day", color = LqColors.muted, fontSize = 11.sp)
                }
                Spacer(Modifier.width(LqSpace.xl))
                SheetStepButton("+", onIncrease)
            }
        }
        Spacer(Modifier.height(LqSpace.md))
        Text(
            text = "Today  ${formatGoal(learnedToday)} / ${formatGoal(goal)}",
            color = LqColors.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(LqSpace.sm))
        LqProgressBar(
            progress = if (goal <= 0) 0f else learnedToday.toFloat() / goal,
            height = 6.dp,
        )
        Spacer(Modifier.height(LqSpace.md))
        Text(
            text = "A word counts once on the day its status changes. Adjust in steps of 100.",
            color = LqColors.muted,
            fontSize = 11.sp,
        )
    }
}

@Composable
fun ReviewSettingsSheet(
    sessionSize: Int,
    random: Boolean,
    onSessionSize: (Int) -> Unit,
    onRandom: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsSheetScaffold(
        title = "Review Settings",
        subtitle = "Tune your flashcard sessions",
        onDismiss = onDismiss,
    ) {
        SheetSectionLabel("Cards per session")
        Row(horizontalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
            listOf(10, 20, 50).forEach { size ->
                LqChip(
                    label = size.toString(),
                    selected = sessionSize == size,
                    onClick = { onSessionSize(size) },
                )
            }
            LqChip(
                label = "All",
                selected = sessionSize <= 0,
                onClick = { onSessionSize(0) },
            )
        }
        Spacer(Modifier.height(LqSpace.lg))
        SheetToggle(
            label = "Shuffle cards",
            description = "Mix levels instead of reviewing lowest levels first.",
            checked = random,
            onToggle = { onRandom(!random) },
        )
    }
}

@Composable
fun WordPopupSheet(
    pronounceOnTap: Boolean,
    autoCreateLingq: Boolean,
    autoTranslate: Boolean,
    translationLanguage: String,
    onPronounceOnTap: (Boolean) -> Unit,
    onAutoCreateLingq: (Boolean) -> Unit,
    onAutoTranslate: (Boolean) -> Unit,
    onTranslationLanguage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsSheetScaffold(
        title = "Word Popup",
        subtitle = "What happens when you tap a word",
        onDismiss = onDismiss,
    ) {
        SheetSectionLabel("Translation language")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
        ) {
            translationLanguageOptions.forEach { (code, label) ->
                LqChip(
                    label = label,
                    selected = translationLanguage == code,
                    onClick = { onTranslationLanguage(code) },
                )
            }
        }
        Spacer(Modifier.height(LqSpace.md))
        Text(
            text = "LingQ dictionary entries stay as they are; the last line of the popup is translated into this language.",
            color = LqColors.muted,
            fontSize = 11.sp,
        )
        Spacer(Modifier.height(LqSpace.lg))
        SheetToggle(
            label = "Translation",
            description = "Translate tapped words and long-pressed sentences into the language above.",
            checked = autoTranslate,
            onToggle = { onAutoTranslate(!autoTranslate) },
        )
        Spacer(Modifier.height(LqSpace.sm))
        Text(
            text = "Translation also runs when you open a vocabulary card or reveal a review card. The selected text is sent to Youdao (dict.youdao.com) or Bing (cn.bing.com); turn it off to keep text on the device. AI explanations send the word and its sentence to the AI endpoint you configured in AI settings.",
            color = LqColors.muted,
            fontSize = 11.sp,
        )
        Spacer(Modifier.height(LqSpace.lg))
        SheetToggle(
            label = "Pronounce on tap",
            description = "Play the word audio as soon as the popup opens.",
            checked = pronounceOnTap,
            onToggle = { onPronounceOnTap(!pronounceOnTap) },
        )
        Spacer(Modifier.height(LqSpace.sm))
        SheetToggle(
            label = "Add new words automatically",
            description = "Tapping a word with no status saves it as a level 1 Inputa.",
            checked = autoCreateLingq,
            onToggle = { onAutoCreateLingq(!autoCreateLingq) },
        )
    }
}

@Composable
fun LessonSettingsSheet(
    mode: String,
    onMode: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsSheetScaffold(
        title = "Lesson Settings",
        subtitle = "Defaults for newly opened lessons",
        onDismiss = onDismiss,
    ) {
        SheetSectionLabel("Reading mode")
        Row(horizontalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
            listOf("Page", "Sentence", "Scroll").forEach { item ->
                LqChip(
                    label = item,
                    selected = mode == item,
                    onClick = { onMode(item) },
                )
            }
        }
        Spacer(Modifier.height(LqSpace.md))
        Text(
            text = when (mode) {
                "Sentence" -> "Shows one sentence at a time with next/previous controls."
                "Scroll" -> "Shows the whole lesson in one continuous scroll."
                else -> "Splits the lesson into full-screen pages."
            },
            color = LqColors.muted,
            fontSize = 12.sp,
        )
    }
}

@Composable
fun NotificationsSheet(
    enabled: Boolean,
    hour: Int,
    minute: Int,
    onToggle: (Boolean) -> Unit,
    onTime: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsSheetScaffold(
        title = "Notifications",
        subtitle = "A daily nudge to keep reading",
        onDismiss = onDismiss,
    ) {
        SheetToggle(
            label = "Daily reading reminder",
            description = if (enabled) {
                "Reminder set for ${reminderTimeLabel(hour, minute)}."
            } else {
                "Get one local notification a day at the time you pick."
            },
            checked = enabled,
            onToggle = { onToggle(!enabled) },
        )
        Spacer(Modifier.height(LqSpace.lg))
        SheetSectionLabel("Reminder time")
        Row(horizontalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
            listOf(8 to 0, 12 to 0, 18 to 0, 20 to 0).forEach { (h, m) ->
                LqChip(
                    label = reminderTimeLabel(h, m),
                    selected = hour == h && minute == m,
                    onClick = { onTime(h, m) },
                )
            }
        }
        Spacer(Modifier.height(LqSpace.md))
        Text(
            text = "Notifications are scheduled on this device. Android may slightly delay them while the phone is idle.",
            color = LqColors.muted,
            fontSize = 11.sp,
        )
    }
}

@Composable
fun InterfaceLanguageSheet(
    current: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsSheetScaffold(
        title = "Interface Language",
        subtitle = "Language of menus and buttons",
        onDismiss = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
            AppLanguage.entries.forEach { language ->
                SheetSelectRow(
                    label = language.label,
                    selected = current == language.code,
                    onClick = {
                        onSelect(language.code)
                        onDismiss()
                    },
                )
            }
        }
        Spacer(Modifier.height(LqSpace.md))
        Text(
            text = "Changes apply immediately.",
            color = LqColors.muted,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun SheetSelectRow(label: String, selected: Boolean, onClick: () -> Unit) {
    com.inputa.next.core.design.LqChip(
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun SpeechSynthesisSheet(
    engine: SpeechEngine,
    mimoKey: String,
    onEngine: (SpeechEngine) -> Unit,
    onSaveMimoKey: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var apiKey by remember(mimoKey) { mutableStateOf(mimoKey) }
    SettingsSheetScaffold(
        title = "Speech synthesis",
        subtitle = "Engine for Import read-aloud preview",
        onDismiss = onDismiss,
    ) {
        SheetSectionLabel("Engine")
        Row(horizontalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
            SpeechEngine.entries.forEach { option ->
                LqChip(
                    label = option.label(),
                    selected = engine == option,
                    onClick = { onEngine(option) },
                )
            }
        }
        Spacer(Modifier.height(LqSpace.md))
        Text(
            text = when (engine) {
                SpeechEngine.System ->
                    "Uses the device Text-to-Speech engine. Text stays on this device."
                SpeechEngine.MiMo ->
                    "Uses MiMo Speech Synthesis for higher-quality article narration."
            },
            color = LqColors.muted,
            fontSize = 12.sp,
        )
        if (engine == SpeechEngine.MiMo) {
            Spacer(Modifier.height(LqSpace.lg))
            Text("API Key", color = LqColors.muted, fontSize = 12.sp)
            Spacer(Modifier.height(LqSpace.sm))
            TextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                modifier = Modifier.fillMaxWidth(),
                label = "MiMo API Key",
                useLabelAsPlaceholder = apiKey.isEmpty(),
                singleLine = true,
                cornerRadius = LqRadius.control,
                visualTransformation = PasswordVisualTransformation(),
                textStyle = MiuixTheme.textStyles.main,
                colors = TextFieldDefaults.textFieldColors(
                    backgroundColor = LqColors.surfaceHigh,
                    labelColor = LqColors.faint,
                    borderColor = LqColors.blue,
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
            )
            Spacer(Modifier.height(LqSpace.lg))
            PrimaryButton(
                label = "Save",
                onClick = { onSaveMimoKey(apiKey.trim()) },
            )
        }
        Spacer(Modifier.height(LqSpace.md))
        Text(
            text = "System TTS keeps text on this device. MiMo sends the article text to api.xiaomimimo.com when you generate preview audio; the key is stored encrypted on this device and is not shared with LingQ or the chat AI.",
            color = LqColors.muted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun SheetStepButton(label: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        backgroundColor = LqColors.surfaceHigh,
        cornerRadius = 20.dp,
        minWidth = 40.dp,
        minHeight = 40.dp,
    ) {
        Text(label, color = LqColors.text, fontSize = 20.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun SheetToggle(
    label: String,
    description: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    top.yukonga.miuix.kmp.basic.BasicComponent(
        title = label,
        summary = description,
        summaryColor = top.yukonga.miuix.kmp.basic.BasicComponentDefaults.summaryColor(color = LqColors.muted),
        endActions = {
            Switch(checked = checked, onCheckedChange = { onToggle() })
        },
        onClick = onToggle,
    )
}
