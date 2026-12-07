package com.inputa.next.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.translate
import com.inputa.next.core.media.LessonPlayer

/**
 * 应用内悬浮播放条：退出课程后继续显示当前课程音频的状态，
 * 提供播放/暂停与停止控制；阅读器内已有自己的控件，此处不显示。
 * [bottomGap] 由 Shell 按页面底部结构给出：底栏上方104dp、
 * 有固定按钮的页面（Start Lesson 等）96dp、其余16dp。
 */
@Composable
fun FloatingPlayerBar(
    state: LessonPlayer.State,
    bottomGap: Dp,
    onToggle: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(30.dp)
    val playing = state.playing
    val language = LocalAppLanguage.current
    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = bottomGap)
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(LqColors.surface)
            .border(1.dp, LqColors.border, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(LqColors.blueStrong)
                    // 加载中（preparing）禁用并转圈：toggle 对 preparing 本来也是空操作。
                    .clickable(enabled = !state.preparing, onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                if (state.preparing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = if (playing) LqIcons.Pause else LqIcons.Play,
                        contentDescription = language.translate(if (playing) "Pause" else "Play"),
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            RawText(
                text = state.entry?.title.orEmpty(),
                color = LqColors.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.size(12.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(LqColors.surfaceHigh)
                    .clickable(onClick = onStop),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = LqIcons.X,
                    contentDescription = language.translate("Stop"),
                    tint = LqColors.muted,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        if (state.durationMs > 0) {
            val progress = (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(LqColors.bg),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(LqColors.blue),
                )
            }
        }
    }
}
