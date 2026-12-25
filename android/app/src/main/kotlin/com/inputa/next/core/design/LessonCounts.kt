package com.inputa.next.core.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inputa.next.core.data.LessonWordStats

@Composable
fun LessonCounts(stats: LessonWordStats?) {
    if (stats?.linked == null || stats.known == null) return
    val labels = listOf("New", "Linked", "Known")
    val values = listOf(stats.newWords, stats.linked, stats.known)
    val colors = listOf(LqColors.blue, LqColors.yellow, LqColors.green)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
        labels.forEachIndexed { index, label ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                LqDot(colors[index], 5.dp)
                Spacer(Modifier.width(LqSpace.xs))
                RawText(
                    text = "${localized(label)} ${values[index]}",
                    color = LqColors.muted,
                    fontSize = LqType.label,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}
