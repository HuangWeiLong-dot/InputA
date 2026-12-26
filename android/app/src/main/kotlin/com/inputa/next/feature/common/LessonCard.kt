package com.inputa.next.feature.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.design.DurationLabel
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LessonKind
import com.inputa.next.core.design.LessonCounts
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.LqType
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.RemoteImage
import com.inputa.next.core.design.Text
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
fun LessonCard(
    lesson: LessonSummary,
    modifier: Modifier = Modifier,
    coverHeight: Dp = 148.dp,
    onClick: () -> Unit,
) {
    Card(
        modifier = modifier,
        onClick = onClick,
        cornerRadius = LqRadius.card,
        insideMargin = PaddingValues(LqSpace.md),
        colors = CardDefaults.defaultColors(color = LqColors.bgSoft, contentColor = LqColors.text),
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        RemoteImage(
            url = lesson.imageUrl,
            title = lesson.title,
            level = lesson.level,
            modifier = Modifier.fillMaxWidth().height(coverHeight).clip(RoundedCornerShape(LqRadius.cover)).background(LqColors.surface),
        )
        Spacer(Modifier.height(LqSpace.sm))
        RawText(
            text = lesson.title,
            color = LqColors.text,
            fontSize = LqType.body,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            minLines = 2,
        )
        if (!lesson.collectionTitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            RawText(
                text = lesson.collectionTitle.orEmpty(),
                color = LqColors.muted,
                fontSize = LqType.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(LqSpace.sm))
        LessonKind(lesson)
        LessonCardData(lesson)
    }
}

@Composable
fun LessonCardData(lesson: LessonSummary) {
    val stats = lesson.localStats
    if (stats?.linked != null && stats.known != null) {
        LessonCounts(stats)
    } else if (!lesson.isCourse) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
            lesson.newWordsCount?.let { Text("$it new", color = LqColors.muted, fontSize = LqType.label) }
            lesson.durationSec?.takeIf { it > 0 }?.let { DurationLabel(it) }
        }
    }
}
