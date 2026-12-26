package com.inputa.next.feature.lesson

import androidx.compose.runtime.remember
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqErrorState
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.LqType
import com.inputa.next.core.design.OverviewAction
import com.inputa.next.core.design.OverviewCover
import com.inputa.next.core.design.OverviewDescription
import com.inputa.next.core.design.OverviewWords
import com.inputa.next.core.design.headerOffset
import com.inputa.next.core.design.PageHeader
import com.inputa.next.core.design.PageScaffold
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.localized
import com.inputa.next.core.design.translate
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.ArrowRight

/** 课程预览：封面、标题、词数统计、Start Lesson。 */
@Composable
fun LessonPreviewScreen(
    onStart: () -> Unit,
    onOpenCourse: (LessonSummary) -> Unit,
    onOpenReview: () -> Unit,
    onOpenChat: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LessonViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val revision by viewModel.completionRevision.collectAsStateWithLifecycle()
    val lesson = remember(state.detail, state.selected, revision) {
        (state.detail?.lesson ?: state.selected)?.let { it.copy(isCompleted = viewModel.completed(it)) }
    }
    val detail = state.detail
    val context = LocalContext.current
    val appLanguage = com.inputa.next.core.design.LocalAppLanguage.current

    LaunchedEffect(state.notice) {
        val message = state.notice
        if (message != null) {
            Toast.makeText(context, appLanguage.translate(message), Toast.LENGTH_SHORT).show()
            viewModel.consumeNotice()
        }
    }

    val scrollState = rememberScrollState()
    PageScaffold(
        scrollOffset = scrollState.headerOffset(),
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        topBar = { PageHeader(title = localized("Lesson preview")) },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().background(LqColors.bg)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(bottom = 120.dp),
            ) {
                OverviewCover(
                    title = lesson?.title.orEmpty(),
                    imageUrl = lesson?.imageUrl,
                    level = lesson?.level,
                    durationSec = lesson?.durationSec,
                    headerHeight = padding.calculateTopPadding(),
                    completed = lesson?.isCompleted == true,
                )
                Column(Modifier.padding(horizontal = LqSpace.xl)) {
                    val collectionId = lesson?.collectionId
                    if (lesson != null && collectionId != null) {
                        val courseTitle = lesson.collectionTitle ?: localized("Course overview")
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(bottom = LqSpace.md),
                            insideMargin = PaddingValues(0.dp),
                            cornerRadius = LqRadius.card,
                        ) {
                            BasicComponent(
                                title = courseTitle,
                                startAction = {
                                    Icon(LqIcons.Layers, null, tint = LqColors.blue, modifier = Modifier.size(20.dp))
                                },
                                endActions = {
                                    Icon(LqIcons.ChevronRight, null, tint = LqColors.muted)
                                },
                                onClick = {
                                    onOpenCourse(
                                        LessonSummary(
                                            id = collectionId,
                                            libraryId = collectionId,
                                            title = courseTitle,
                                            imageUrl = lesson.imageUrl,
                                            audioUrl = null,
                                            durationSec = null,
                                            level = lesson.level,
                                            newWordsCount = null,
                                            collectionTitle = null,
                                            collectionId = null,
                                            isCompleted = false,
                                            isTaken = false,
                                            isCourse = true,
                                        ),
                                    )
                                },
                            )
                        }
                    } else if (!lesson?.collectionTitle.isNullOrBlank()) {
                        RawText(
                            lesson?.collectionTitle.orEmpty(), color = LqColors.muted,
                            fontSize = LqType.body, modifier = Modifier.padding(bottom = LqSpace.md),
                        )
                    }
                    OverviewWords(
                        local = lesson?.localStats,
                        total = detail?.totalWords,
                        unique = detail?.uniqueWords,
                        newWords = detail?.newWords ?: lesson?.newWordsCount,
                        loading = state.loading,
                    )
                    OverviewDescription(detail?.description, detail?.tags.orEmpty())

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = LqSpace.xl),
                        horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
                    ) {
                        OverviewAction(
                            icon = if (state.bookmarked) LqIcons.Bookmarked else LqIcons.Bookmark,
                            label = if (state.bookmarked) "Saved" else "Bookmark",
                            active = state.bookmarked,
                            modifier = Modifier.weight(1f),
                            onClick = viewModel::toggleBookmark,
                        )
                        OverviewAction(
                            icon = LqIcons.Headphones,
                            label = if (state.inPlaylist) "In Playlist" else "Playlist",
                            active = state.inPlaylist,
                            modifier = Modifier.weight(1f),
                            onClick = viewModel::addToPlaylist,
                        )
                        OverviewAction(
                            icon = LqIcons.Check,
                            label = if (lesson?.isCompleted == true) "Mark incomplete" else "Complete",
                            active = lesson?.isCompleted == true,
                            modifier = Modifier.weight(1f),
                            onClick = viewModel::markComplete,
                        )
                    }

                    Spacer(Modifier.height(LqSpace.xl))
                    Spacer(Modifier.height(LqSpace.xl))
                    Text(
                        text = "Study Tools",
                        color = LqColors.textStrong,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(LqSpace.sm))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = LqRadius.card,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        StudyToolRow(
                            icon = LqIcons.Cards,
                            title = "Review Inputas",
                            subtitle = "Flip through the words you are learning",
                            onClick = onOpenReview,
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = LqSpace.lg),
                            color = LqColors.border,
                        )
                        StudyToolRow(
                            icon = LqIcons.Bot,
                            title = "AI Tutor",
                            subtitle = "Ask about this lesson or its words",
                            onClick = onOpenChat,
                        )
                    }

                    if (state.error != null) {
                        Spacer(Modifier.height(LqSpace.lg))
                        LqErrorState(message = state.error.orEmpty(), onRetry = viewModel::load)
                    }
                    Spacer(Modifier.height(LqSpace.xl))
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, LqColors.bg.copy(alpha = 0.92f), LqColors.bg),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = LqSpace.xl, vertical = LqSpace.lg),
            ) {
                PrimaryButton(
                    label = if (lesson?.isCompleted == true) "Read Again" else "Start Lesson",
                    onClick = onStart,
                    enabled = lesson != null,
                )
            }
        }
    }
}

@Composable
private fun StudyToolRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    BasicComponent(
        onClick = onClick,
        insideMargin = PaddingValues(horizontal = LqSpace.lg, vertical = LqSpace.md),
        startAction = {
            Box(
                modifier = Modifier
                    .padding(end = LqSpace.md)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(LqColors.blueSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = LqColors.blue, modifier = Modifier.size(18.dp))
            }
        },
        endActions = {
            Icon(
                MiuixIcons.Basic.ArrowRight,
                contentDescription = null,
                tint = LqColors.faint,
                modifier = Modifier.size(10.dp, 16.dp),
            )
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(title, color = LqColors.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = LqColors.muted, fontSize = 11.sp)
        }
    }
}
