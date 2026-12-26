package com.inputa.next.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inputa.next.core.data.LessonWordStats
import java.text.NumberFormat
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults

@Composable
internal fun OverviewCover(
    title: String,
    imageUrl: String?,
    level: Int?,
    durationSec: Int?,
    headerHeight: Dp,
    lessonCount: Int? = null,
    completed: Boolean = false,
) {
    Box(Modifier.fillMaxWidth().heightIn(min = 284.dp)) {
        RemoteImage(imageUrl, title, level, modifier = Modifier.matchParentSize())
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.60f),
                    0.38f to Color.Black.copy(alpha = 0.10f),
                    0.75f to LqColors.bg.copy(alpha = 0.80f),
                    1f to LqColors.bg,
                ),
            ),
        )
        Column(
            Modifier.align(Alignment.BottomStart)
                .padding(horizontal = LqSpace.xl)
                .padding(top = headerHeight + LqSpace.xl, bottom = LqSpace.md),
            verticalArrangement = Arrangement.spacedBy(LqSpace.sm),
        ) {
            RawText(
                title, color = LqColors.textStrong, fontSize = 26.sp,
                lineHeight = 31.sp, fontWeight = FontWeight.Bold,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(LqSpace.md),
                verticalArrangement = Arrangement.spacedBy(LqSpace.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (lessonCount != null) OverviewMeta(LqIcons.BookOpen, localized("Lessons ($lessonCount)"))
                if (durationSec != null && durationSec > 0) {
                    OverviewMeta(LqIcons.Headphones, overviewDuration(durationSec))
                }
                LqLevelBadge(level)
                if (completed) OverviewMeta(LqIcons.Check, localized("Completed"), LqColors.green)
            }
        }
    }
}

internal fun overviewDuration(seconds: Int): String {
    val minutes = seconds / 60
    val remaining = (seconds % 60).toString().padStart(2, '0')
    if (minutes < 60) return "$minutes:$remaining"
    return "${minutes / 60}:${(minutes % 60).toString().padStart(2, '0')}:$remaining"
}

@Composable
private fun OverviewMeta(icon: ImageVector, label: String, tint: Color = LqColors.muted) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LqSpace.xs)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        RawText(label, color = tint, fontSize = LqType.body)
    }
}

@Composable
internal fun OverviewWords(
    local: LessonWordStats?,
    total: Int?,
    unique: Int?,
    newWords: Int?,
    loading: Boolean = false,
) {
    val totalCount = local?.total ?: total
    val uniqueCount = local?.unique ?: unique
    val newCount = local?.newWords ?: newWords
    if (!loading && totalCount == null && uniqueCount == null && newCount == null) return
    val formatter = remember { NumberFormat.getIntegerInstance() }
    Column(verticalArrangement = Arrangement.spacedBy(LqSpace.md)) {
        if (loading || totalCount != null || uniqueCount != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
                for ((label, value) in listOf("Total Words" to totalCount, "Unique Words" to uniqueCount)) {
                    Card(
                        modifier = Modifier.weight(1f),
                        cornerRadius = LqRadius.card,
                        insideMargin = PaddingValues(LqSpace.lg),
                        colors = CardDefaults.defaultColors(color = LqColors.surface),
                    ) {
                        Text(label, color = LqColors.muted, fontSize = LqType.body)
                        Spacer(Modifier.height(LqSpace.xs))
                        if (loading && value == null) {
                            LqShimmerBox(Modifier.size(64.dp, 28.dp))
                        } else {
                            RawText(
                                value?.let { formatter.format(it) } ?: "—",
                                color = LqColors.textStrong, fontSize = LqType.headline,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
        val categories = buildList {
            if (newCount != null) add(WordGroup("New Words", newCount, LqColors.blue))
            local?.linked?.let { add(WordGroup("Linked", it, LqColors.yellow)) }
            local?.known?.let { add(WordGroup("Known Words", it, LqColors.green)) }
            if (local != null) {
                val ignored = local.unique - sumOf { it.count }
                if (ignored > 0) add(WordGroup("Ignored", ignored, LqColors.muted))
            }
        }
        if (local != null && local.unique > 0) {
            Row(
                Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(LqRadius.pill)),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                categories.filter { it.count > 0 }.forEach { group ->
                    Box(Modifier.weight(group.count.toFloat()).fillMaxHeight().background(group.color))
                }
            }
        }
        if (categories.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(LqSpace.xl),
                verticalArrangement = Arrangement.spacedBy(LqSpace.sm),
            ) {
                categories.forEach { group ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        LqDot(group.color, 7.dp)
                        Text(group.label, color = LqColors.muted, fontSize = LqType.caption)
                        RawText(
                            formatter.format(group.count), color = LqColors.textStrong,
                            fontWeight = FontWeight.SemiBold, fontSize = LqType.body,
                        )
                    }
                }
            }
        }
        if (totalCount != null || uniqueCount != null || newCount != null) {
            Text(
                if (local != null) "On-device word counts" else "LingQ word counts",
                color = LqColors.muted, fontSize = LqType.label,
            )
        }
    }
}

private data class WordGroup(val label: String, val count: Int, val color: Color)

@Composable
internal fun OverviewDescription(description: String?, tags: List<String>) {
    if (description.isNullOrBlank() && tags.isEmpty()) return
    Column(Modifier.padding(top = LqSpace.xl), verticalArrangement = Arrangement.spacedBy(LqSpace.md)) {
        if (!description.isNullOrBlank()) {
            RawText(description, color = LqColors.text, fontSize = LqType.bodyLarge, lineHeight = 23.sp)
        }
        if (tags.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
            ) {
                tags.forEach { tag ->
                    RawText(
                        tag, color = LqColors.muted, fontSize = LqType.caption,
                        modifier = Modifier.background(LqColors.surfaceHigh, RoundedCornerShape(LqRadius.control))
                            .padding(horizontal = LqSpace.md, vertical = LqSpace.sm),
                    )
                }
            }
        }
    }
}

@Composable
internal fun OverviewAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        LqIconButton(
            icon, localized(label), onClick, size = 48.dp,
            tint = if (active) LqColors.blue else LqColors.text,
            background = if (active) LqColors.blueSoft else LqColors.surface,
        )
        Spacer(Modifier.height(LqSpace.xs))
        Text(label, color = if (active) LqColors.blue else LqColors.muted, fontSize = LqType.caption)
    }
}
