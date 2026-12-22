package com.inputa.next.core.design

import com.inputa.next.core.data.flagForLanguageOrNull
import com.inputa.next.core.data.normalizeLanguage
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import java.util.Locale
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 底栏四个 tab；＋ 是动作，不是 tab。 */
enum class NextTab(val label: String, val icon: ImageVector) {
    Home("Home", LqIcons.Home),
    Explore("Explore", LqIcons.Search),
    Playlist("Lessons", LqIcons.BookOpen),
    Vocabulary("Vocabulary", LqIcons.LingqBubble),
}

/**
 * LingQ 7 底栏：没有整块实心底，只有一层半透明模糊胶囊，
 * 内容会从下面透出来；[backdrop] 是页面录制的模糊图层。
 */
@Composable
fun FrostedBottomBar(
    tab: NextTab,
    onTab: (NextTab) -> Unit,
    onCreate: () -> Unit,
    createContentDescription: String,
    modifier: Modifier = Modifier,
    backdrop: GraphicsLayer? = null,
) {
    FrostedBarRow(backdrop, modifier) {
        TabSlot(NextTab.Home, tab, onTab)
        TabSlot(NextTab.Explore, tab, onTab)
        CreateSlot(onCreate, createContentDescription)
        TabSlot(NextTab.Vocabulary, tab, onTab)
        TabSlot(NextTab.Playlist, tab, onTab)
    }
}

@Composable
internal fun FrostedBarRow(
    backdrop: GraphicsLayer?,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(30.dp)
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .onGloballyPositioned { origin = it.positionInRoot() }
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .height(74.dp)
                .drawBehind {
                    val layer = backdrop ?: return@drawBehind
                    val path = Path().apply {
                        addRoundRect(
                            RoundRect(0f, 0f, size.width, size.height, CornerRadius(30.dp.toPx())),
                        )
                    }
                    clipPath(path) {
                        translate(left = -origin.x, top = -origin.y) {
                            drawLayer(layer)
                        }
                    }
                }
                .clip(shape)
                .background(Color(0xFF101014).copy(alpha = 0.40f))
                .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TabSlot(
    target: NextTab,
    current: NextTab,
    onTab: (NextTab) -> Unit,
) {
    val active = target == current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, label = "tab-press")
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxSize()
            .clickable(interactionSource = interaction, indication = null) { onTab(target) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .size(46.dp)
                .clip(CircleShape)
                .background(if (active) LqColors.blueDeep else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = target.icon,
                contentDescription = target.label,
                tint = when {
                    active -> LqColors.blue
                    pressed -> Color.White
                    else -> LqColors.text
                },
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.CreateSlot(
    onCreate: () -> Unit,
    contentDescription: String,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, label = "create-press")
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .size(48.dp)
                .clip(CircleShape)
                .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                .clickable(interactionSource = interaction, indication = null, onClick = onCreate),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = LqIcons.Plus,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/** 主按钮：LingQ 蓝、白色文字、胶囊。按下反馈交给 Miuix 的 Button。 */
@Composable
fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    height: Dp = 52.dp,
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(height),
        enabled = enabled && !loading,
        cornerRadius = LqRadius.pill,
        minWidth = 0.dp,
        minHeight = height,
        colors = ButtonDefaults.buttonColors(
            color = LqColors.blueStrong,
            disabledColor = LqColors.surfaceHigh,
            contentColor = Color.White,
            disabledContentColor = LqColors.muted,
        ),
        insideMargin = PaddingValues(0.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                progress = null,
                size = 20.dp,
                strokeWidth = 2.dp,
                colors = ProgressIndicatorDefaults.progressIndicatorColors(
                    foregroundColor = Color.White,
                    disabledForegroundColor = Color.White,
                    backgroundColor = Color.Transparent,
                ),
            )
        } else {
            Text(
                text = label,
                color = if (enabled) Color.White else LqColors.muted,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun SecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 46.dp,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(height),
        enabled = enabled,
        cornerRadius = LqRadius.pill,
        minWidth = 0.dp,
        minHeight = height,
        colors = ButtonDefaults.buttonColors(
            color = LqColors.surface,
            disabledColor = LqColors.surface,
            contentColor = LqColors.text,
            disabledContentColor = LqColors.faint,
        ),
        insideMargin = PaddingValues(horizontal = LqSpace.xl, vertical = 0.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = LqColors.text, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(LqSpace.sm))
        }
        Text(label, color = LqColors.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun LqIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    tint: Color = LqColors.text,
    background: Color = LqColors.surface,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(size),
        backgroundColor = background,
        cornerRadius = size / 2,
        minWidth = size,
        minHeight = size,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun LqSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = LqColors.textStrong,
            fontSize = LqType.section,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (action != null && onAction != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(LqRadius.pill))
                    .clickable(onClick = onAction)
                    .padding(horizontal = LqSpace.md, vertical = LqSpace.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(action, color = LqColors.blue, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Icon(
                    LqIcons.ChevronRight,
                    contentDescription = null,
                    tint = LqColors.blue,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

/**
 * 课程等级徽章。LingQ 用 1–6 级，这里按 Beginner / Intermediate / Advanced
 * 三档着色，与筛选器文案一致。
 *
 * `compact` 用于封面左上角：底片是深色半透明，保证在浅色封面上也读得出来；
 * 等级未知时整枚徽章不渲染，不用问号或短横伪造等级。
 */
@Composable
fun LqLevelBadge(level: Int?, modifier: Modifier = Modifier, compact: Boolean = false) {
    if (level == null) return
    val onCover = compact
    val (tint, background) = if (onCover) {
        val coverTint = when {
            level <= 2 -> LqColors.blue
            level <= 4 -> LqColors.yellow
            else -> Color(0xFFFF8A80)
        }
        coverTint to Color.Black.copy(alpha = 0.55f)
    } else {
        when {
            level <= 2 -> LqColors.blue to LqColors.blueSoft
            level <= 4 -> LqColors.yellow to LqColors.yellowSoft
            else -> LqColors.red to LqColors.red.copy(alpha = 0.14f)
        }
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(LqRadius.pill))
            .background(background)
            .padding(
                horizontal = if (compact) LqSpace.sm else LqSpace.md,
                vertical = if (compact) 1.dp else 3.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = level.toString(),
            color = tint,
            fontSize = if (compact) 10.sp else 11.sp,
            fontWeight = FontWeight.Bold,
        )
        if (!compact) {
            Spacer(Modifier.width(3.dp))
            Text(
                text = LessonLevelLabel(level),
                color = tint,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

private fun LessonLevelLabel(level: Int): String = when {
    level <= 2 -> "Beg."
    level <= 4 -> "Int."
    else -> "Adv."
}

@Composable
fun LqProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    brush: Brush = Brush.horizontalGradient(listOf(LqColors.greenStrong, LqColors.blue)),
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(LqRadius.pill))
            .background(LqColors.surfaceHigh),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(height)
                .clip(RoundedCornerShape(LqRadius.pill))
                .background(brush),
        )
    }
}

@Composable
fun LqDot(color: Color, size: Dp = 6.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
fun LqChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(LqRadius.pill))
            .background(if (selected) LqColors.textStrong else LqColors.surface)
            .border(
                1.dp,
                if (selected) Color.Transparent else LqColors.border,
                RoundedCornerShape(LqRadius.pill),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = LqSpace.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(LqSpace.xs))
        }
        Text(
            text = label,
            color = if (selected) Color(0xFF111113) else LqColors.text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

@Composable
fun LqEmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = LqIcons.BookOpen,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionHeight: Dp = 46.dp,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = LqSpace.xxxl, horizontal = LqSpace.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(LqColors.surface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = LqColors.muted, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(LqSpace.lg))
        Text(
            text = title,
            color = LqColors.textStrong,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(LqSpace.xs))
        Text(
            text = message,
            color = LqColors.muted,
            fontSize = 13.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(LqSpace.lg))
            SecondaryButton(label = actionLabel, onClick = onAction, height = actionHeight)
        }
    }
}

@Composable
fun LqErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = LqSpace.xxxl, horizontal = LqSpace.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            color = LqColors.muted,
            fontSize = 13.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(LqSpace.lg))
        SecondaryButton(label = "Try again", onClick = onRetry, icon = LqIcons.Refresh)
    }
}

@Composable
fun LqLoading(modifier: Modifier = Modifier, label: String? = null) {
    Column(
        modifier = modifier.fillMaxWidth().padding(LqSpace.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(
            progress = null,
            size = 26.dp,
            strokeWidth = 2.dp,
            colors = ProgressIndicatorDefaults.progressIndicatorColors(
                foregroundColor = LqColors.blue,
                disabledForegroundColor = LqColors.blue,
                backgroundColor = LqColors.surfaceHigh,
            ),
        )
        if (label != null) {
            Spacer(Modifier.height(LqSpace.md))
            Text(label, color = LqColors.muted, fontSize = 12.sp)
        }
    }
}

/** 课程封面。图片加载失败时用等级色渐变兜底，不留白块。 */
@Composable
fun LessonCoverFallback(
    level: Int?,
    title: String,
    modifier: Modifier = Modifier,
) {
    val colors = when {
        level == null -> listOf(LqColors.surfaceHigh, LqColors.surface)
        level <= 2 -> listOf(Color(0xFF274A73), Color(0xFF16283F))
        level <= 4 -> listOf(Color(0xFF5A4A20), Color(0xFF2E2717))
        else -> listOf(Color(0xFF5A2A28), Color(0xFF2E1B1A))
    }
    Box(
        modifier = modifier.background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title.trim().take(1).uppercase(),
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun DurationLabel(
    seconds: Int?,
    modifier: Modifier = Modifier,
    color: Color = LqColors.muted,
) {
    if (seconds == null || seconds <= 0) return
    val minutes = seconds / 60
    val text = if (minutes >= 60) {
        "${minutes / 60}h ${minutes % 60}m"
    } else {
        "${minutes.coerceAtLeast(1)}m"
    }
    Text(
        text = text,
        color = color,
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** 胶囊搜索框：Explore 与 Vocabulary 共用。 */
@Composable
fun LqSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        cornerRadius = LqRadius.pill,
        label = placeholder,
        useLabelAsPlaceholder = true,
        singleLine = true,
        textStyle = MiuixTheme.textStyles.main,
        colors = TextFieldDefaults.textFieldColors(
            backgroundColor = LqColors.surface,
            labelColor = LqColors.muted,
            borderColor = LqColors.blue,
        ),
        insideMargin = DpSize(LqSpace.lg, LqSpace.md),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                focusManager.clearFocus()
                onSubmit()
            },
        ),
        leadingIcon = {
            Icon(LqIcons.Search, contentDescription = null, tint = LqColors.muted, modifier = Modifier.size(19.dp))
        },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(
                    onClick = {
                        onValueChange("")
                        onSubmit()
                    },
                    backgroundColor = Color.Transparent,
                    cornerRadius = 13.dp,
                    minWidth = 26.dp,
                    minHeight = 26.dp,
                ) {
                    Icon(LqIcons.X, contentDescription = "Clear", tint = LqColors.muted, modifier = Modifier.size(13.dp))
                }
            }
        } else {
            null
        },
    )
}

/** 紧凑数字：1,234 / 12.3K / 1.2M。统计界面共用一套规则，避免各处小数位不一致。 */
fun formatCompactNumber(value: Int): String = when {
    value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
    value >= 10_000 -> String.format(Locale.US, "%.1fK", value / 1_000.0)
    value >= 1_000 -> String.format(Locale.US, "%,d", value)
    else -> value.toString()
}

/**
 * 统一的统计数字（#34 的动效）：加载中是呼吸骨架，拿到值后从 0 缓动到实际值。
 * Home / Stats / 课程详情只调字号与颜色，不再各写一份动画。
 */
@Composable
fun LqAnimatedCount(
    value: Int?,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    color: Color = LqColors.textStrong,
    fontSize: TextUnit = LqType.title,
    fontWeight: FontWeight? = FontWeight.Bold,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    pulseSize: DpSize = DpSize(36.dp, 18.dp),
    durationMillis: Int = 700,
) {
    when {
        loading -> LqCountPulse(modifier = modifier, size = pulseSize, color = color)
        value == null -> Text(
            text = "—",
            modifier = modifier,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            letterSpacing = letterSpacing,
        )

        else -> {
            val animated = remember { Animatable(0f) }
            LaunchedEffect(value) {
                animated.animateTo(
                    targetValue = value.toFloat(),
                    animationSpec = tween(durationMillis = durationMillis, easing = EaseOutCubic),
                )
            }
            Text(
                text = formatCompactNumber(animated.value.roundToInt()),
                modifier = modifier,
                color = color,
                fontSize = fontSize,
                fontWeight = fontWeight,
                letterSpacing = letterSpacing,
            )
        }
    }
}

/** 加载占位：短骨架条按透明度呼吸，真实数字到达后滚动进场。 */
@Composable
fun LqCountPulse(
    modifier: Modifier = Modifier,
    size: DpSize = DpSize(36.dp, 18.dp),
    color: Color = LqColors.textStrong,
) {
    val transition = rememberInfiniteTransition(label = "count-pulse")
    val alpha = transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "count-pulse-alpha",
    ).value
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = alpha)),
    )
}

/**
 * 语言徽章：能拿到国旗就画国旗，拿不到就退化成两字母代码。
 *
 * 之前直接用 `flagForLanguage`，未收录的语种会渲染成一个地球，看起来像图标没加载；
 * 兜底用代码后至少能看出是哪门语言。
 */
@Composable
fun LqFlagBadge(
    code: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val flag = flagForLanguageOrNull(code)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size / 3))
            .background(if (flag == null) LqColors.blueSoft else LqColors.surfaceHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (flag != null) {
            Text(text = flag, fontSize = (size.value * 0.5f).sp)
        } else {
            Text(
                text = normalizeLanguage(code).uppercase().take(2),
                color = LqColors.blue,
                fontSize = (size.value * 0.3f).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** 标注数字来源的小胶囊：本机计算 vs LingQ 服务端值。 */
@Composable
fun LqSourceTag(
    label: String,
    modifier: Modifier = Modifier,
    tint: Color = LqColors.faint,
    background: Color = LqColors.surfaceHigh,
) {
    Text(
        text = label,
        modifier = modifier
            .clip(RoundedCornerShape(LqRadius.pill))
            .background(background)
            .padding(horizontal = LqSpace.sm, vertical = 1.dp),
        color = tint,
        fontSize = 9.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
        maxLines = 1,
    )
}

/**
 * 内容到达前的占位块：一条从右往左扫过的浅色高光。
 *
 * 卡片、行、统计数字都用它，避免加载过程中出现空白或跳动。
 */
@Composable
fun LqShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = LqRadius.control,
    color: Color = LqColors.surfaceHigh,
    highlight: Color = LqColors.surfaceHigh.copy(alpha = 0.45f),
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = EaseOutCubic),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer-progress",
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(color)
            .drawBehind {
                val sweep = size.width * 1.2f
                val start = -sweep + progress * (size.width + sweep * 2f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, highlight, Color.Transparent),
                        startX = start,
                        endX = start + sweep,
                    ),
                )
            },
    )
}

// ---------------------------------------------------------------------------
// Quiet Library 共享件（对齐 Explore 0.6.1 已发布设计，仅 Vocabulary / Lessons 选用）
//
// 以下组件均为新增可选 API，不改变上方旧组件的签名与默认值，
// 因此 Settings / Reader / Import / Home / Stats 等调用方保持原样。
// ---------------------------------------------------------------------------

/**
 * Quiet Library 标题栏：左对齐大标题 + 右上角可选工具。
 *
 * 大字体或窄屏时标题从 hero 30sp 降到 headline 24sp；根节点自己吃一次状态栏 inset。
 * [subtitle] 仅在需要时显示为标题下方一行弱化说明（Vocabulary 计数、Lessons 概览）。
 */
@Composable
fun LqQuietTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    rawTitle: Boolean = false,
    titleModifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding(),
    ) {
        val fontScale = LocalDensity.current.fontScale
        val compactTitle = maxWidth < 340.dp || fontScale >= 1.4f
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (leading == null) LqSpace.xl else LqSpace.sm,
                    end = LqSpace.sm,
                    top = LqSpace.xs,
                    bottom = LqSpace.sm,
                )
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = LqSpace.sm)
                    .then(titleModifier),
            ) {
                RawText(
                    text = if (rawTitle) title else localized(title),
                    color = LqColors.textStrong,
                    fontSize = if (compactTitle) LqType.headline else LqType.hero,
                    lineHeight = if (compactTitle) 30.sp else 36.sp,
                    letterSpacing = if (compactTitle) (-0.4).sp else (-0.6).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                    modifier = Modifier.semantics { heading() },
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = LqColors.muted,
                        fontSize = LqType.caption,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            actions()
        }
    }
}

/**
 * Quiet Library 搜索框：50dp 高、14dp 圆角的 surface 面，默认无描边，聚焦才淡入 1dp 半透明蓝边。
 *
 * 整块视觉面都放在 BasicTextField 的 decorationBox 里，字段自身就是 50dp 的整面焦点目标；
 * 清除按钮是独立 48dp 可点区，只在非空时出现，描述文案走当前界面语言。
 */
@Composable
fun LqQuietSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val shape = RoundedCornerShape(LqRadius.control)
    val borderColor by animateColorAsState(
        targetValue = if (focused) LqColors.blue.copy(alpha = 0.5f) else Color.Transparent,
        animationSpec = tween(150),
        label = "quietSearchFocusBorder",
    )

    // 搜索框聚焦时拦截系统返回：只收键盘、清焦点，不导航、不清查询与结果。
    BackHandler(enabled = focused) {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(shape)
            .background(LqColors.surface)
            .border(1.dp, borderColor, shape),
        singleLine = true,
        textStyle = TextStyle(
            color = LqColors.text,
            fontSize = LqType.bodyLarge,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Normal,
        ),
        cursorBrush = SolidColor(LqColors.blue),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                focusManager.clearFocus()
                onSubmit()
            },
        ),
        interactionSource = interaction,
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .padding(start = 16.dp, end = if (value.isEmpty()) 16.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    LqIcons.Search,
                    contentDescription = null,
                    tint = LqColors.muted,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = LqColors.muted,
                            fontSize = LqType.bodyLarge,
                            lineHeight = 20.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (value.isNotEmpty()) {
                    QuietSearchClearButton(
                        contentDescription = LocalAppLanguage.current.translate("Clear"),
                        onClick = {
                            onValueChange("")
                            onSubmit()
                        },
                    )
                }
            }
        },
    )
}

/** 搜索清除按钮：48×48 命中区、16dp X 图标；按下才出现 surfaceHigh 圆底与 0.94 缩放。 */
@Composable
private fun QuietSearchClearButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(100),
        label = "quietSearchClearScale",
    )
    val background by animateColorAsState(
        targetValue = if (pressed) LqColors.surfaceHigh else Color.Transparent,
        animationSpec = tween(100),
        label = "quietSearchClearBackground",
    )
    Box(
        modifier = modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(LqRadius.pill))
            .background(background)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            LqIcons.X,
            contentDescription = contentDescription,
            tint = LqColors.muted,
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * Quiet Library 裸文字刻度项：外层 ≥48dp 命中，内层 32dp 临时按压底，底部居中 2×16dp 选中线。
 *
 * 选中 = 蓝字 + 短蓝线，未选 = muted 文字；不使用托盘或边框。
 * 调用方负责在外层容器上加 selectableGroup()，并自行管理横向滚动与边缘淡出。
 */
@Composable
fun LqQuietRailItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rawLabel: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val textColor by animateColorAsState(
        targetValue = if (selected) LqColors.blue else LqColors.muted,
        animationSpec = tween(170),
        label = "quietRailText",
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) LqColors.blue else Color.Transparent,
        animationSpec = tween(170),
        label = "quietRailIndicator",
    )
    val pressBackground by animateColorAsState(
        targetValue = if (pressed) LqColors.surfaceHigh.copy(alpha = 0.7f) else Color.Transparent,
        animationSpec = tween(100),
        label = "quietRailPress",
    )

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = {
                    if (!selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(top = 2.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(min = 40.dp)
                    .heightIn(min = 32.dp)
                    .clip(RoundedCornerShape(LqRadius.chip))
                    .background(pressBackground)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (rawLabel) {
                    RawText(
                        text = label,
                        color = textColor,
                        fontSize = LqType.body,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                } else {
                    Text(
                        text = label,
                        color = textColor,
                        fontSize = LqType.body,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .width(16.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(indicatorColor),
            )
        }
    }
}

/**
 * Quiet Library 区块标题：19sp 半粗标题 + 可选计数 + 可选蓝色文字动作（≥48dp 命中区）。
 *
 * 与 Explore 使用的 [LqSectionHeader] 视觉同源，但动作不带箭头、计数与标题同级行内，
 * 适配 Lessons 的 Clear / New lesson 这类命令式操作。
 */
@Composable
fun LqQuietSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = LqSpace.xxl, bottom = LqSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = LqColors.textStrong,
            fontSize = LqType.section,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (count != null && count > 0) {
            Text(
                text = count.toString(),
                color = LqColors.faint,
                fontSize = LqType.caption,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = LqSpace.sm),
            )
        }
        if (actionLabel != null && onAction != null) {
            Box(
                modifier = Modifier
                    .widthIn(min = 48.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(LqRadius.pill))
                    .clickable(role = Role.Button, onClick = onAction),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionLabel,
                    color = LqColors.blue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = LqSpace.md),
                )
            }
        }
    }
}
