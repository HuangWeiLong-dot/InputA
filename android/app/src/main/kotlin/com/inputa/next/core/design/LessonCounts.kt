package com.inputa.next.core.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import com.inputa.next.core.data.LessonWordStats

@Composable
fun LessonCounts(stats: LessonWordStats?) {
    if (stats?.linked == null || stats.known == null) return
    RawText(
        text = "${localized("New")} ${stats.newWords} · ${localized("Linked")} ${stats.linked} · ${localized("Known")} ${stats.known}",
        color = LqColors.muted,
        fontSize = 11.sp,
        lineHeight = 16.sp,
    )
}
