package com.inputa.next.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.design.AppLanguage
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.translate
import com.inputa.next.feature.common.ProfileSheet
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.ArrowRight

private enum class SettingsSheet {
    DailyGoal,
    Review,
    WordPopup,
    Lesson,
    Notifications,
    Interface,
    Profile,
    SpeechSynthesis,
}

/**
 * 设置页。所有行都接到真实存储或页面，不再有「下一阶段」的占位提示。
 *
 * #37：AI 配置只保留一个入口（打开 ChatScreen 的 AI setup），其余 AI 界面深链到同一处；
 * 深色是唯一主题，原来的 Theme 行与 ThemeSheet 已删除。
 *
 * #78：Stats 与 Import Lesson 这两行和底栏/首页重复，已删除；设置只保留真正属于设置的东西。
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenMethod: () -> Unit,
    onOpenHelp: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val fontSize by viewModel.fontSize.collectAsStateWithLifecycle()
    val lineHeight by viewModel.lineHeight.collectAsStateWithLifecycle()
    val autoTts by viewModel.autoTts.collectAsStateWithLifecycle()
    val speechEngine by viewModel.speechEngine.collectAsStateWithLifecycle()
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val uiLanguage = com.inputa.next.core.design.LocalAppLanguage.current
    val displayName by viewModel.displayName.collectAsStateWithLifecycle()
    val avatarPath by viewModel.avatarPath.collectAsStateWithLifecycle()
    val dailyGoal by viewModel.dailyGoal.collectAsStateWithLifecycle()
    val reviewSize by viewModel.reviewSessionSize.collectAsStateWithLifecycle()
    val reviewRandom by viewModel.reviewRandom.collectAsStateWithLifecycle()
    val pronounceOnTap by viewModel.pronounceOnTap.collectAsStateWithLifecycle()
    val autoCreateLingq by viewModel.autoCreateLingq.collectAsStateWithLifecycle()
    val autoTranslate by viewModel.autoTranslate.collectAsStateWithLifecycle()
    val translationLanguage by viewModel.translationLanguage.collectAsStateWithLifecycle()
    val readerMode by viewModel.readerMode.collectAsStateWithLifecycle()
    val reminderEnabled by viewModel.reminderEnabled.collectAsStateWithLifecycle()
    val reminderHour by viewModel.reminderHour.collectAsStateWithLifecycle()
    val reminderMinute by viewModel.reminderMinute.collectAsStateWithLifecycle()

    var sheet by rememberSaveable { mutableStateOf<SettingsSheet?>(null) }

    LaunchedEffect(Unit) { viewModel.refreshProfile() }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.setReminderEnabled(true)
        } else {
            Toast.makeText(
                context,
                uiLanguage.translate("Notification permission is required for reminders."),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val toggleReminder: (Boolean) -> Unit = { enabled ->
        val needsPermission = enabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.setReminderEnabled(enabled)
        }
    }

    BackHandler(enabled = sheet != null) { sheet = null }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        topBar = {
            SmallTopAppBar(
                title = "Settings",
                color = LqColors.bg,
                titleColor = LqColors.textStrong,
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        backgroundColor = Color.Transparent,
                        cornerRadius = 20.dp,
                        minWidth = 40.dp,
                        minHeight = 40.dp,
                    ) {
                        Icon(
                            LqIcons.ArrowLeft,
                            contentDescription = "Back",
                            tint = LqColors.text,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = LqSpace.xxxl),
        ) {
            SettingsGroup("LEARNING") {
                SettingRow(
                    label = "Daily Goal",
                    value = "${formatGoal(dailyGoal)} words",
                    icon = LqIcons.TrendingUp,
                    onClick = { sheet = SettingsSheet.DailyGoal },
                )
                SettingRow(
                    label = "Review Settings",
                    value = if (reviewSize <= 0) "All cards" else "$reviewSize cards",
                    icon = LqIcons.Cards,
                    onClick = { sheet = SettingsSheet.Review },
                )
                SettingRow(
                    label = "Word Popup",
                    value = translationLanguageLabel(translationLanguage),
                    icon = LqIcons.Layers,
                    onClick = { sheet = SettingsSheet.WordPopup },
                )
                SettingRow(
                    label = "Lesson Settings",
                    value = readerMode,
                    icon = LqIcons.BookOpen,
                    onClick = { sheet = SettingsSheet.Lesson },
                )
            }

            SettingsGroup("AI") {
                // 唯一的 AI 入口：Provider / Model / 编辑配置都收进这一行。
                SettingRow(
                    label = "AI settings",
                    value = viewModel.aiSummary(),
                    icon = LqIcons.Bot,
                    onClick = onOpenChat,
                )
                SettingRow(
                    label = "Speech synthesis",
                    value = viewModel.speechSummary(),
                    icon = LqIcons.MusicNote,
                    onClick = { sheet = SettingsSheet.SpeechSynthesis },
                )
            }

            SettingsGroup("READER") {
                StepperRow(
                    label = "Font Size",
                    value = fontSize.toInt().toString(),
                    icon = LqIcons.Type,
                    onMinus = viewModel::decreaseFont,
                    onPlus = viewModel::increaseFont,
                )
                StepperRow(
                    label = "Line Spacing",
                    value = String.format("%.1fx", lineHeight),
                    icon = LqIcons.List,
                    onMinus = viewModel::decreaseLineHeight,
                    onPlus = viewModel::increaseLineHeight,
                )
                ToggleRow(
                    label = "Auto Text-to-Speech",
                    checked = autoTts,
                    icon = LqIcons.Volume,
                    onToggle = viewModel::toggleAutoTts,
                )
            }

            SettingsGroup("LANGUAGES") {
                SettingRow(
                    label = "Active Language",
                    value = viewModel.language.uppercase(),
                    icon = LqIcons.Globe,
                    onClick = onOpenLanguages,
                )
                SettingRow(
                    label = "Interface Language",
                    value = AppLanguage.fromCode(appLanguage).label,
                    icon = LqIcons.Type,
                    onClick = { sheet = SettingsSheet.Interface },
                )
            }

            SettingsGroup("APP") {
                SettingRow(
                    label = "Notifications",
                    value = if (reminderEnabled) {
                        "Daily at ${reminderTimeLabel(reminderHour, reminderMinute)}"
                    } else {
                        "Off"
                    },
                    icon = LqIcons.Bell,
                    onClick = { sheet = SettingsSheet.Notifications },
                )
            }

            SettingsGroup("HELP") {
                SettingRow("The LingQ Method", null, LqIcons.BookOpen, onOpenMethod)
                SettingRow("Help & Support", null, LqIcons.Info, onOpenHelp)
            }

            SettingsGroup("ACCOUNT") {
                SettingRow(
                    label = "Signed in as",
                    value = displayName,
                    icon = LqIcons.Check,
                    onClick = { sheet = SettingsSheet.Profile },
                )
                SettingRow(
                    label = "Sign Out",
                    value = null,
                    icon = LqIcons.LogOut,
                    danger = true,
                    onClick = {
                        viewModel.signOut()
                        onSignedOut()
                    },
                )
            }

            // 面板必须留在 Scaffold 的 content 里：Miuix 的弹层靠 Scaffold 通过
            // CompositionLocal 提供的 host 渲染，写在 Scaffold 外面会拿不到 host，
            // 面板被静默丢弃，表现就是点了设置行完全没有反应。
            when (sheet) {
                SettingsSheet.DailyGoal -> DailyGoalSheet(
                    goal = dailyGoal,
                    learnedToday = viewModel.learnedToday,
                    onIncrease = viewModel::increaseDailyGoal,
                    onDecrease = viewModel::decreaseDailyGoal,
                    onDismiss = { sheet = null },
                )

                SettingsSheet.Review -> ReviewSettingsSheet(
                    sessionSize = reviewSize,
                    random = reviewRandom,
                    onSessionSize = viewModel::setReviewSessionSize,
                    onRandom = viewModel::setReviewRandom,
                    onDismiss = { sheet = null },
                )

                SettingsSheet.WordPopup -> WordPopupSheet(
                    pronounceOnTap = pronounceOnTap,
                    autoCreateLingq = autoCreateLingq,
                    autoTranslate = autoTranslate,
                    translationLanguage = translationLanguage,
                    onPronounceOnTap = viewModel::setPronounceOnTap,
                    onAutoCreateLingq = viewModel::setAutoCreateLingq,
                    onAutoTranslate = viewModel::setAutoTranslate,
                    onTranslationLanguage = viewModel::setTranslationLanguage,
                    onDismiss = { sheet = null },
                )

                SettingsSheet.Lesson -> LessonSettingsSheet(
                    mode = readerMode,
                    onMode = viewModel::setReaderMode,
                    onDismiss = { sheet = null },
                )

                SettingsSheet.Notifications -> NotificationsSheet(
                    enabled = reminderEnabled,
                    hour = reminderHour,
                    minute = reminderMinute,
                    onToggle = toggleReminder,
                    onTime = viewModel::setReminderTime,
                    onDismiss = { sheet = null },
                )

                SettingsSheet.Interface -> InterfaceLanguageSheet(
                    current = appLanguage,
                    onSelect = viewModel::setAppLanguage,
                    onDismiss = { sheet = null },
                )

                SettingsSheet.SpeechSynthesis -> SpeechSynthesisSheet(
                    engine = speechEngine,
                    mimoKey = viewModel.mimoKey(),
                    onEngine = viewModel::setSpeechEngine,
                    onSaveMimoKey = { key ->
                        viewModel.saveMimoKey(key)
                        sheet = null
                    },
                    onDismiss = { sheet = null },
                )

                SettingsSheet.Profile -> ProfileSheet(
                    username = displayName,
                    avatarPath = avatarPath,
                    onPickAvatar = viewModel::saveAvatar,
                    onSave = { name ->
                        viewModel.saveDisplayName(name)
                        sheet = null
                    },
                    onDismiss = { sheet = null },
                    bottomPadding = LqSpace.xxxl,
                )

                null -> Unit
            }
        }
    }
}

/** 分组标题 + Miuix Card，行间距和圆角交给主题。 */
@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.padding(top = LqSpace.md)) {
        SmallTitle(
            text = title,
            textColor = LqColors.faint,
            insideMargin = PaddingValues(horizontal = LqSpace.xl, vertical = LqSpace.xs),
        )
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LqSpace.lg),
            insideMargin = PaddingValues(0.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun SettingRow(
    label: String,
    value: String?,
    icon: ImageVector,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    BasicComponent(
        title = label,
        titleColor = BasicComponentDefaults.titleColor(
            color = if (danger) LqColors.red else LqColors.text,
        ),
        summary = value?.takeIf { it.isNotBlank() },
        summaryColor = BasicComponentDefaults.summaryColor(color = LqColors.muted),
        startAction = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (danger) LqColors.red else LqColors.muted,
                modifier = Modifier
                    .padding(end = LqSpace.md)
                    .size(18.dp),
            )
        },
        endActions = if (danger) {
            null
        } else {
            {
                Icon(
                    MiuixIcons.Basic.ArrowRight,
                    contentDescription = null,
                    tint = LqColors.faint,
                    modifier = Modifier.size(10.dp, 16.dp),
                )
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun StepperRow(
    label: String,
    value: String,
    icon: ImageVector,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    BasicComponent(
        title = label,
        summary = value,
        summaryColor = BasicComponentDefaults.summaryColor(color = LqColors.muted),
        startAction = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LqColors.muted,
                modifier = Modifier
                    .padding(end = LqSpace.md)
                    .size(18.dp),
            )
        },
        endActions = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton("-", onMinus)
                Spacer(Modifier.width(LqSpace.sm))
                StepButton("+", onPlus)
            }
        },
    )
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        backgroundColor = LqColors.surfaceHigh,
        cornerRadius = 15.dp,
        minWidth = 30.dp,
        minHeight = 30.dp,
    ) {
        Text(label, color = LqColors.text, fontSize = 16.sp)
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    icon: ImageVector,
    onToggle: () -> Unit,
) {
    BasicComponent(
        title = label,
        startAction = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LqColors.muted,
                modifier = Modifier
                    .padding(end = LqSpace.md)
                    .size(18.dp),
            )
        },
        endActions = {
            Switch(
                checked = checked,
                onCheckedChange = { onToggle() },
            )
        },
        onClick = onToggle,
    )
}
