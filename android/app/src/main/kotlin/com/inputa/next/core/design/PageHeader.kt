package com.inputa.next.core.design

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
private val LocalHeaderScrolled = compositionLocalOf { false }

private val LocalBackdrop = staticCompositionLocalOf<GraphicsLayer?> { null }
private val glassDistance = 64.dp

// 只在过渡区间内更新顶栏，继续滚动长列表时保持稳定。
@Composable
internal fun ScrollState.headerOffset(): Dp {
    val density = LocalDensity.current
    return remember(this, density) {
        derivedStateOf { with(density) { value.toDp().coerceAtMost(glassDistance) } }
    }.value
}

@Composable
internal fun LazyListState.headerOffset(): Dp {
    val density = LocalDensity.current
    return remember(this, density) {
        derivedStateOf {
            val first = layoutInfo.visibleItemsInfo.firstOrNull()
            when {
                first?.index == 0 -> with(density) { (-first.offset).toDp().coerceIn(0.dp, glassDistance) }
                canScrollBackward -> glassDistance
                else -> 0.dp
            }
        }
    }.value
}

@Composable
internal fun LazyGridState.headerOffset(): Dp {
    val density = LocalDensity.current
    return remember(this, density) {
        derivedStateOf {
            val first = layoutInfo.visibleItemsInfo.firstOrNull()
            when {
                first?.index == 0 -> with(density) { (-first.offset.y).toDp().coerceIn(0.dp, glassDistance) }
                canScrollBackward -> glassDistance
                else -> 0.dp
            }
        }
    }.value
}

@Composable
internal fun PageScaffold(
    modifier: Modifier,
    containerColor: Color,
    scrollOffset: Dp,
    contentWindowInsets: WindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
    showHeader: Boolean = true,
    controls: (@Composable () -> Unit)? = null,
    topBar: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val source = rememberGraphicsLayer()
    val layer = rememberGraphicsLayer()
    val radius = with(LocalDensity.current) { 22.dp.toPx() }
    val effect = remember(radius) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) BlurEffect(radius, radius, TileMode.Clamp) else null
    }
    val glassAlpha = (scrollOffset / glassDistance).coerceIn(0f, 1f)
    val capture = showHeader && effect != null && (glassAlpha > 0f || controls != null)
    var cropHeight by remember { mutableIntStateOf(0) }
    Scaffold(
        modifier = modifier,
        containerColor = containerColor,
        contentWindowInsets = contentWindowInsets,
        topBar = {
            if (showHeader) {
                Column(
                    Modifier
                        .statusBarsPadding()
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                        .onGloballyPositioned {
                            cropHeight = (it.positionInRoot().y + it.size.height + radius * 2).toInt()
                        },
                ) {
                    CompositionLocalProvider(
                        LocalHeaderScrolled provides (scrollOffset > 0.dp),
                        LocalBackdrop provides if (capture) layer else null,
                    ) {
                        Box(Modifier.fillMaxWidth().padding(horizontal = LqSpace.md, vertical = LqSpace.xs)) {
                            // 只渐变玻璃、底色和描边，文字与按钮始终保持清晰。
                            if (glassAlpha > 0f) {
                                Box(
                                    Modifier.matchParentSize()
                                        .graphicsLayer { alpha = glassAlpha }
                                        .pageGlass(RoundedCornerShape(28.dp)),
                                )
                            }
                            Box(Modifier.padding(LqSpace.xs)) { topBar() }
                        }
                        controls?.invoke()
                    }
                }
            }
        },
    ) { padding ->
        // 正文只录制一次，顶栏和筛选面板共用同一张模糊背景。
        Box(Modifier.fillMaxSize().drawWithContent {
            if (capture) {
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
internal fun Modifier.pageGlass(shape: RoundedCornerShape, borderColor: Color = Color.White.copy(alpha = 0.10f)): Modifier {
    val backdrop = LocalBackdrop.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    return clip(shape)
        .onGloballyPositioned { origin = it.positionInRoot() }
        .drawBehind {
            if (backdrop != null) translate(-origin.x, -origin.y) { drawLayer(backdrop) }
        }
        .background(if (backdrop != null) LqColors.surface.copy(alpha = 0.72f) else LqColors.surface)
        .border(1.dp, borderColor, shape)
}

@Composable
internal fun PageHeader(
    title: String,
    subtitle: String? = null,
    showLanguage: Boolean = false,
    singleLine: Boolean = false,
    actions: (@Composable () -> Unit)? = null,
) {
    val profile = LocalHeaderProfile.current
    val compact = singleLine || LocalHeaderScrolled.current
    val language = if (showLanguage) {
        val level = profile.level?.let { "Lv.$it" } ?: localized("All")
        "${profile.language.uppercase()} · $level"
    } else null
    val secondary = language ?: subtitle
    var titleClipped by remember(title, compact) { mutableStateOf(false) }
    var subtitleClipped by remember(secondary, compact) { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    val titleScroll = rememberScrollState()
    val openDetails = if (titleClipped || subtitleClipped || titleScroll.maxValue in 1 until Int.MAX_VALUE) {
        Modifier.clickable { showDetails = true }
    } else Modifier

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).clip(CircleShape)
                .clickable(onClickLabel = localized("Edit Profile"), onClick = profile.edit),
            contentAlignment = Alignment.Center,
        ) {
            AvatarImage(
                profile.avatar, profile.name,
                modifier = Modifier.size(36.dp).clip(CircleShape).background(LqColors.surfaceHigh),
                fontSize = 14.sp,
            )
        }
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = LqSpace.sm)
                .heightIn(max = 160.dp).verticalScroll(titleScroll),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RawText(
                text = title,
                modifier = openDetails.semantics { heading() },
                color = LqColors.textStrong,
                fontSize = 16.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = if (compact) 1 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { titleClipped = it.hasVisualOverflow },
            )
            if (!secondary.isNullOrBlank()) {
                RawText(
                    text = secondary,
                    modifier = if (showLanguage) {
                        Modifier.clickable(onClickLabel = localized("Switch language"), onClick = profile.languages)
                    } else openDetails,
                    color = LqColors.blue,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center,
                    maxLines = if (compact) 1 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { subtitleClipped = it.hasVisualOverflow },
                )
            }
        }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (actions != null) {
                actions()
            } else {
                profile.settings?.let {
                    LqIconButton(LqIcons.Settings, localized("Settings"), it, size = 48.dp, background = Color.Transparent)
                }
            }
        }
    }
    if (showDetails) {
        LqBottomSheet(title = localized("Title"), onDismiss = { showDetails = false }) {
            RawText(title, color = LqColors.textStrong, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            if (!secondary.isNullOrBlank()) {
                RawText(secondary, color = LqColors.muted, fontSize = 15.sp, modifier = Modifier.padding(top = LqSpace.sm))
            }
        }
    }
}
