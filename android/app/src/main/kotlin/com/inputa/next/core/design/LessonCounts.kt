package com.inputa.next.core.design

import androidx.compose.foundation.layout.Column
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
fun LessonCounts(stats: LessonWordStats?, reserveSpace: Boolean = false) {
    val available = stats?.linked != null && stats.known != null
    if (!available && !reserveSpace) return
    val labels = listOf("New", "Linked", "Known")
    val values = listOf(stats?.newWords, stats?.linked, stats?.known)
    val colors = listOf(LqColors.blue, LqColors.yellow, LqColors.green)
    if (reserveSpace) {
        Column {
            labels.forEachIndexed { index, label ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (available) {
                        LqDot(colors[index], 6.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    RawText(
                        text = if (available) "${localized(label)} ${values[index]}" else "",
                        color = LqColors.muted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LqDot(LqColors.blue, 6.dp)
            Spacer(Modifier.width(6.dp))
            val names = labels.map { localized(it) }
            RawText(
                text = names.indices.joinToString(" · ") { "${names[it]} ${values[it]}" },
                color = LqColors.muted,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
        }
    }
}
