package com.inputa.next.feature.languages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.lessonLevelLabel
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqEmptyState
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqLoading
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSectionHeader
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.localized
import com.inputa.next.feature.home.HomeViewModel
import com.inputa.next.feature.home.LanguageRow
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTopAppBar

/** 头像点进来的语言切换页；写入本地选择后回到首页重新拉数据。 */
@Composable
fun LanguagePickerScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (state.languages.isEmpty()) viewModel.load(refresh = true)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            SmallTopAppBar(
                title = localized("Learning Languages"),
                subtitle = localized("Switch what you're studying"),
                color = LqColors.bg,
                titleColor = LqColors.textStrong,
                subtitleColor = LqColors.muted,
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
                            contentDescription = localized("Back"),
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
                .padding(padding),
        ) {
            LevelSlider(
                level = state.languageLevel,
                onLevel = viewModel::setLanguageLevel,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LqSpace.xl)
                    .padding(top = LqSpace.md, bottom = LqSpace.md),
            )

            when {
                state.languagesLoading && state.languages.isEmpty() -> LqLoading(label = "Loading languages…")

                state.languages.isEmpty() -> LqEmptyState(
                    title = "No languages found",
                    message = "Choose a language to start reading.",
                    icon = LqIcons.Globe,
                    actionLabel = "Retry",
                    onAction = { viewModel.load(refresh = true) },
                )

                else -> {
                    val active = state.languages.firstOrNull { it.code == state.languageCode }
                    val others = state.languages.filterNot { it.code == state.languageCode }
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = LqSpace.xl,
                            end = LqSpace.xl,
                            bottom = LqSpace.xxxl,
                        ),
                        verticalArrangement = Arrangement.spacedBy(LqSpace.sm),
                    ) {
                        if (active != null) {
                            item(key = "current-header") {
                                LqSectionHeader(title = "Current language")
                                Spacer(Modifier.height(LqSpace.xs))
                            }
                            item(key = "current") {
                                LanguageRow(
                                    language = active,
                                    selected = true,
                                    onClick = {},
                                )
                            }
                        }
                        item(key = "all-header") {
                            Spacer(Modifier.height(LqSpace.md))
                            LqSectionHeader(title = "All languages")
                            Spacer(Modifier.height(LqSpace.xs))
                        }
                        items(others, key = { it.code }) { language ->
                            LanguageRow(
                                language = language,
                                selected = false,
                                onClick = {
                                    viewModel.selectLanguage(language.code)
                                    onBack()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 当前学习语言的等级滑块：0 = 全部等级，1–6 = LingQ 等级。 */
@Composable
private fun LevelSlider(
    level: Int?,
    onLevel: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var sliderValue by remember(level) { mutableStateOf((level ?: 0).toFloat()) }
    val selectedLevel = sliderValue.roundToInt().coerceIn(0, 6).takeIf { it in 1..6 }
    Card(
        modifier = modifier,
        cornerRadius = LqRadius.card,
        insideMargin = PaddingValues(LqSpace.lg),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Course level",
                color = LqColors.textStrong,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = lessonLevelLabel(selectedLevel),
                color = LqColors.blue,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            onValueChangeFinished = {
                val selected = sliderValue.roundToInt().coerceIn(0, 6)
                onLevel(selected.takeIf { it in 1..6 })
            },
            valueRange = 0f..6f,
            steps = 5,
            showKeyPoints = true,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("All", color = LqColors.faint, fontSize = 10.sp)
            Text("Level 6", color = LqColors.faint, fontSize = 10.sp)
        }
        Spacer(Modifier.height(LqSpace.sm))
        Text(
            text = "Sets the course level for the language you pick; Home and Explore use it to filter lessons.",
            color = LqColors.faint,
            fontSize = 10.sp,
            lineHeight = 14.sp,
        )
    }
}
