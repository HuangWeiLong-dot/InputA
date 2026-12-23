package com.inputa.next.feature.review

import android.widget.Toast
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.Meaning
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqLevelBadge
import com.inputa.next.core.design.LqLoading
import com.inputa.next.core.design.LqProgressBar
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.SecondaryButton
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.localized
import com.inputa.next.core.design.translate
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TextButton

/** 闪卡复习：真实 cards + 状态升降 + review 回写。 */
@Composable
fun ReviewScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    lessonTerms: Set<String>? = null,
    viewModel: ReviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val appLanguage = com.inputa.next.core.design.LocalAppLanguage.current

    LaunchedEffect(lessonTerms) { viewModel.load(lessonTerms) }

    LaunchedEffect(state.notice) {
        val message = state.notice
        if (message != null) {
            Toast.makeText(context, appLanguage.translate(message), Toast.LENGTH_SHORT).show()
            viewModel.consumeNotice()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            SmallTopAppBar(
                title = localized("Review"),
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
                            contentDescription = localized("Back"),
                            tint = LqColors.text,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                },
                actions = {
                    if (!state.done && state.cards.isNotEmpty()) {
                        TextButton(
                            text = localized("Skip"),
                            onClick = viewModel::skip,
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
                .navigationBarsPadding(),
        ) {
            when {
                state.loading -> LqLoading(label = "Preparing review…")

                state.done -> DoneState(
                    lesson = lessonTerms != null,
                    reviewed = state.cards.size,
                    onBack = onBack,
                    onAgain = { viewModel.load(lessonTerms) },
                )

                state.current != null -> {
                    val card = state.current!!
                    Column(modifier = Modifier.padding(horizontal = LqSpace.xl)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${state.index + 1} / ${state.cards.size}",
                                color = LqColors.muted,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f),
                            )
                            LqLevelBadge(level = card.level)
                        }
                        Spacer(Modifier.height(LqSpace.sm))
                        LqProgressBar(
                            progress = (state.index + 1).toFloat() / state.cards.size,
                            height = 4.dp,
                        )
                        Spacer(Modifier.height(LqSpace.lg))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Card(
                                onClick = { if (!state.revealed) viewModel.reveal() },
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 28.dp,
                                insideMargin = PaddingValues(
                                    horizontal = LqSpace.xl,
                                    vertical = LqSpace.xxxl,
                                ),
                                colors = CardDefaults.defaultColors(color = LqColors.surface),
                            ) {
                                RawText(
                                    text = card.term,
                                    color = LqColors.textStrong,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (card.tags.isNotEmpty()) {
                                    Spacer(Modifier.height(LqSpace.sm))
                                    Text(
                                        text = card.tags.take(3).joinToString(" · "),
                                        color = LqColors.faint,
                                        fontSize = 11.sp,
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Center,
                                    )
                                }
                                Spacer(Modifier.height(LqSpace.lg))
                                HorizontalDivider(color = LqColors.border)
                                Spacer(Modifier.height(LqSpace.lg))
                                if (!state.revealed) {
                                    Text(
                                        text = "Tap to reveal",
                                        color = LqColors.muted,
                                        fontSize = 13.sp,
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Center,
                                    )
                                } else {
                                    RevealedMeanings(
                                        meanings = state.meanings,
                                        translation = state.translation,
                                        loading = state.meaningsLoading || state.translationLoading,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(LqSpace.lg))
                        if (!state.revealed) {
                            PrimaryButton(label = "Show answer", onClick = viewModel::reveal)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(LqSpace.md)) {
                                Box(modifier = Modifier.weight(1f)) {
                                    SecondaryButton(
                                        label = "Don't know",
                                        onClick = { viewModel.grade(known = false) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                Button(
                                    onClick = { viewModel.grade(known = true) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                    cornerRadius = LqRadius.pill,
                                    minWidth = 0.dp,
                                    minHeight = 46.dp,
                                    colors = ButtonDefaults.buttonColors(
                                        color = LqColors.greenStrong,
                                        disabledColor = LqColors.surfaceHigh,
                                        contentColor = Color(0xFF07130B),
                                        disabledContentColor = LqColors.muted,
                                    ),
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    Text(
                                        text = "Know",
                                        color = Color(0xFF07130B),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(LqSpace.xl))
                    }
                }
            }
        }
    }
}

/** 翻开后的释义与译文：保留 meanings 的 take(3)，译文单独一行。 */
@Composable
private fun RevealedMeanings(
    meanings: List<Meaning>,
    translation: String?,
    loading: Boolean,
) {
    val entries = meanings.take(3)
    val machine = translation?.takeIf { it.isNotBlank() }
    if (entries.isEmpty() && machine == null) {
        Text(
            text = if (loading) "Looking up…" else "No saved meaning",
            color = LqColors.faint,
            fontSize = 14.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        return
    }
    entries.forEach { meaning ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RawText(
                text = meaning.text,
                color = LqColors.text,
                fontSize = 17.sp,
                textAlign = TextAlign.Center,
            )
            meaning.locale?.takeIf { it.isNotBlank() }?.let { locale ->
                Text(
                    text = locale.uppercase(),
                    color = LqColors.faint,
                    fontSize = 9.sp,
                )
            }
        }
    }
    if (machine != null) {
        Spacer(Modifier.height(6.dp))
        RawText(
            text = machine,
            color = LqColors.text,
            fontSize = 17.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DoneState(lesson: Boolean, reviewed: Int, onBack: () -> Unit, onAgain: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = LqSpace.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(LqColors.knownStart, LqColors.knownEnd)),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(LqIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(LqSpace.xl))
        Text(
            text = "All caught up!",
            color = LqColors.textStrong,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(LqSpace.xs))
        Text(
            text = if (reviewed > 0) "You reviewed $reviewed Inputa words." else if (lesson) "No linked words in this lesson" else "No Inputa words are due right now.",
            color = LqColors.muted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(LqSpace.xl))
        PrimaryButton(label = if (lesson) "Back" else "Back to vocabulary", onClick = onBack)
        Spacer(Modifier.height(LqSpace.sm))
        TextButton(
            text = localized("Review again"),
            onClick = onAgain,
        )
    }
}
