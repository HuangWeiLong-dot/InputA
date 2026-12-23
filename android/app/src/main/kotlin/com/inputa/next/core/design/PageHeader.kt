package com.inputa.next.core.design

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Scaffold

internal data class HeaderProfile(
    val name: String,
    val avatar: String?,
    val language: String,
    val level: Int?,
    val edit: () -> Unit,
    val languages: () -> Unit,
    val settings: (() -> Unit)?,
)

internal val LocalHeaderProfile = compositionLocalOf<HeaderProfile> { error("Missing shell") }

// 只录制正文，避免把顶栏自身或弹层画回玻璃背景。
@Composable
internal fun PageScaffold(
    modifier: Modifier,
    containerColor: Color,
    contentWindowInsets: WindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
    showHeader: Boolean = true,
    topBar: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val blur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val source = rememberGraphicsLayer()
    val layer = rememberGraphicsLayer()
    val radius = with(LocalDensity.current) { 22.dp.toPx() }
    val effect = remember(radius) { if (blur) BlurEffect(radius, radius, TileMode.Clamp) else null }
    var cropHeight by remember { mutableIntStateOf(0) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Scaffold(
        modifier = modifier,
        containerColor = containerColor,
        contentWindowInsets = contentWindowInsets,
        topBar = {
            if (showHeader) Box(Modifier.statusBarsPadding().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = LqSpace.md, vertical = LqSpace.xs)) {
                val shape = RoundedCornerShape(28.dp)
                Box(
                    Modifier.fillMaxWidth().clip(shape)
                        .onGloballyPositioned {
                            origin = it.positionInRoot()
                            cropHeight = (origin.y + it.size.height + radius * 2).toInt()
                        }
                        .drawBehind {
                            if (blur) translate(-origin.x, -origin.y) { drawLayer(layer) }
                        }
                        .background(if (blur) LqColors.surface.copy(alpha = 0.72f) else LqColors.surface)
                        .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
                        .padding(horizontal = LqSpace.xs, vertical = LqSpace.xs),
                ) { topBar() }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().drawWithContent {
            if (blur && showHeader) {
                source.record { this@drawWithContent.drawContent() }
                val height = cropHeight.coerceIn(1, size.height.toInt().coerceAtLeast(1))
                layer.record(size = IntSize(size.width.toInt(), height)) { drawLayer(source) }
                layer.renderEffect = effect
                drawLayer(source)
            } else drawContent()
        }) { content(padding) }
    }
}

@Composable
internal fun PageHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val profile = LocalHeaderProfile.current
    val scale = LocalDensity.current.fontScale
    Layout(content = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                LqIconButton(LqIcons.ArrowLeft, localized("Back"), onBack, size = 48.dp, background = Color.Transparent)
            }
            Box(Modifier.size(48.dp).clip(CircleShape)
                .clickable(onClickLabel = localized("Edit Profile"), onClick = profile.edit),
                contentAlignment = Alignment.Center) {
                AvatarImage(profile.avatar, profile.name,
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(LqColors.surfaceHigh),
                    fontSize = 14.sp)
            }
            Column(Modifier.widthIn(min = 52.dp, max = 64.dp).heightIn(min = 48.dp)
                .clickable(onClickLabel = localized("Switch language"), onClick = profile.languages),
                verticalArrangement = Arrangement.Center) {
                RawText(profile.name, color = LqColors.textStrong, fontSize = 13.sp,
                    fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val level = profile.level?.let { "Lv.$it" } ?: localized("All")
                RawText("${profile.language.uppercase()} · $level", color = LqColors.muted,
                    fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            actions()
            profile.settings?.let {
                LqIconButton(LqIcons.Settings, localized("Settings"), it, size = 48.dp, background = Color.Transparent)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.semantics { heading() }) {
            RawText(title, color = LqColors.textStrong, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                RawText(subtitle, color = LqColors.blue, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }) { children, constraints ->
        val width = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val minStart = if (onBack == null) 100.dp else 148.dp
        val end = children[1].measure(loose.copy(maxWidth = (width - minStart.roundToPx()).coerceAtLeast(0)))
        val start = children[0].measure(loose.copy(maxWidth = width - end.width))
        // 以两侧较宽者为准，标题保持屏幕居中；空间不足时独占一行。
        val available = width - 2 * maxOf(start.width, end.width) - 8.dp.roundToPx()
        val stacked = available < (112.dp * scale).roundToPx()
        val center = children[2].measure(loose.copy(maxWidth = if (stacked) (width - 24.dp.roundToPx()).coerceAtLeast(0) else available))
        val row = maxOf(start.height, end.height, if (stacked) 0 else center.height)
        layout(width, row + if (stacked) center.height + 6.dp.roundToPx() else 0) {
            start.placeRelative(0, (row - start.height) / 2)
            end.placeRelative(width - end.width, (row - end.height) / 2)
            center.placeRelative((width - center.width) / 2, if (stacked) row else (row - center.height) / 2)
        }
    }
}
