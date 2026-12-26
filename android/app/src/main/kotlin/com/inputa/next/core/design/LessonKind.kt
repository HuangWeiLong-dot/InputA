package com.inputa.next.core.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inputa.next.core.data.LessonSummary

@Composable
fun LessonKind(lesson: LessonSummary, showCount: Boolean = true) {
    val count = lesson.lessonCount?.takeIf { showCount && lesson.isCourse && it > 0 }
    val label = if (lesson.isCourse) localized("Collection") else localized("Lesson")
    val tint = if (lesson.isCourse) LqColors.blue else LqColors.muted
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (lesson.isCourse) LqIcons.Layers else LqIcons.BookOpen,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
        RawText(
            text = if (count == null) label else "$label · $count ${localized("Lessons")}",
            color = tint,
            fontSize = 11.sp,
            lineHeight = 16.sp,
        )
    }
}
