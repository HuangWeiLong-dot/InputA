package com.inputa.next.core.design

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.defaultTextStyles

/**
 * LingQ 7 深色令牌。只做深色，避免两套色板互相污染。
 *
 * 底色/卡片来自截图，品牌色取自 APK 资源表：
 * blue #2E75CD、green #02A622、indigo #091A2F。
 */
object LqColors {
    val bg = Color(0xFF111113)
    val bgSoft = Color(0xFF17171A)
    val surface = Color(0xFF1C1C1E)
    val surfaceHigh = Color(0xFF2C2C2E)
    val border = Color(0xFF2E2E32)
    val scrim = Color(0xCC000000)

    val textStrong = Color(0xFFFFFFFF)
    val text = Color(0xFFF2F2F7)
    val muted = Color(0xFFA1A1A8)
    val faint = Color(0xFF6E6E76)

    val blue = Color(0xFF4D9BFF)
    val blueStrong = Color(0xFF2E75CD)
    val blueDeep = Color(0xFF1B4B8F)
    val blueSoft = Color(0xFF14263C)

    val green = Color(0xFF33C759)
    val greenStrong = Color(0xFF02A622)
    val greenSoft = Color(0xFF12301C)

    val yellow = Color(0xFFF5C451)
    val yellowSoft = Color(0xFF392E15)

    val orange = Color(0xFFFF9F0A)
    val red = Color(0xFFFF453A)
    val purple = Color(0xFFB08CFF)

    /** Known Words 蓝青渐变。 */
    val knownStart = Color(0xFF2E75CD)
    val knownEnd = Color(0xFF19A974)
}

object LqSpace {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 6.dp
    val md = 10.dp
    val lg = 14.dp
    val xl = 18.dp
    val xxl = 22.dp
    val xxxl = 30.dp
}

object LqRadius {
    val chip = 10.dp
    val control = 14.dp
    val cover = 14.dp
    val card = 20.dp
    val sheet = 26.dp
    val pill = 999.dp
}

/** 界面字号。阅读器正文另有自己的排版。 */
object LqType {
    val micro = 10.sp
    val label = 11.sp
    val caption = 12.sp
    val body = 14.sp
    val bodyLarge = 15.sp
    val title = 17.sp
    val section = 19.sp
    val headline = 24.sp
    val hero = 30.sp
}

/**
 * 把 LingQ 深色令牌映射成 Miuix 的语义色板。
 *
 * Miuix 组件只认 [Colors] 里的 primary / surfaceContainer / outline 这些名字，
 * 这里保证它们全部落在 [LqColors] 上，避免出现两套互相打架的配色。
 */
private fun lqMiuixColors(): Colors = darkColorScheme(
    primary = LqColors.blueStrong,
    onPrimary = Color.White,
    primaryVariant = LqColors.blue,
    onPrimaryVariant = Color(0xFFCFE3FF),
    error = LqColors.red,
    onError = Color.White,
    errorContainer = Color(0xFF3A1614),
    onErrorContainer = Color(0xFFFFDAD6),
    disabledPrimary = LqColors.surfaceHigh,
    disabledOnPrimary = LqColors.muted,
    disabledPrimaryButton = LqColors.surfaceHigh,
    disabledOnPrimaryButton = LqColors.faint,
    disabledPrimarySlider = LqColors.border,
    primaryContainer = LqColors.blueSoft,
    onPrimaryContainer = LqColors.blue,
    secondary = LqColors.surfaceHigh,
    onSecondary = LqColors.text,
    secondaryVariant = LqColors.border,
    onSecondaryVariant = LqColors.muted,
    disabledSecondary = LqColors.surface,
    disabledOnSecondary = LqColors.faint,
    disabledSecondaryVariant = LqColors.surface,
    disabledOnSecondaryVariant = LqColors.faint,
    secondaryContainer = LqColors.surfaceHigh,
    onSecondaryContainer = LqColors.muted,
    secondaryContainerVariant = LqColors.surfaceHigh,
    onSecondaryContainerVariant = LqColors.muted,
    tertiaryContainer = LqColors.greenSoft,
    onTertiaryContainer = LqColors.green,
    tertiaryContainerVariant = LqColors.yellowSoft,
    background = LqColors.bg,
    onBackground = LqColors.text,
    onBackgroundVariant = LqColors.muted,
    surface = LqColors.surface,
    onSurface = LqColors.text,
    surfaceVariant = LqColors.surfaceHigh,
    onSurfaceSecondary = LqColors.text,
    onSurfaceVariantSummary = LqColors.muted,
    onSurfaceVariantActions = LqColors.faint,
    disabledOnSurface = LqColors.faint,
    surfaceContainer = LqColors.surface,
    onSurfaceContainer = LqColors.text,
    onSurfaceContainerVariant = LqColors.muted,
    surfaceContainerHigh = LqColors.surfaceHigh,
    onSurfaceContainerHigh = LqColors.text,
    surfaceContainerHighest = LqColors.surfaceHigh,
    onSurfaceContainerHighest = LqColors.textStrong,
    outline = LqColors.border,
    dividerLine = LqColors.border,
    windowDimming = LqColors.scrim,
    sliderKeyPoint = LqColors.blue.copy(alpha = 0.3f),
    sliderKeyPointForeground = LqColors.blue,
    sliderBackground = Color.White.copy(alpha = 0.14f),
)

/**
 * Miuix 文本等级映射到 [LqType]。
 *
 * 这里的每一档都被 Miuix 组件按语义使用：`BasicComponent` 的行标题取 `headline1`、
 * 副标题取 `body2`，`TextField` 取 `main`，所以只能按「行标题 / 正文 / 辅助文字」
 * 的实际用途给字号，不能把手写页面的视觉字号直接搬过来，否则设置页那种
 * 一行标题会被放大成 30sp 的巨型文本。
 */
private fun lqMiuixTextStyles(): TextStyles {
    fun style(
        size: Int,
        weight: FontWeight = FontWeight.Normal,
        letterSpacing: Double = 0.0,
    ) = TextStyle(
        fontSize = size.sp,
        lineHeight = (size * 1.28).sp,
        fontWeight = weight,
        letterSpacing = letterSpacing.sp,
    )
    return defaultTextStyles(
        // 正文与输入框。
        main = style(15),
        paragraph = style(15),
        body1 = style(15),
        // 行副标题 / 说明文字。
        body2 = style(13),
        button = style(15, FontWeight.Medium),
        footnote1 = style(12),
        footnote2 = style(11),
        // 列表行标题，与 Miuix 的 17sp 基准对齐。
        headline1 = style(16, FontWeight.Medium),
        headline2 = style(16, FontWeight.SemiBold),
        subtitle = style(13, FontWeight.Medium),
        // 页面级大标题。
        title1 = style(30, FontWeight.Bold, -0.6),
        title2 = style(24, FontWeight.Bold, -0.4),
        title3 = style(19, FontWeight.SemiBold, -0.2),
        title4 = style(17, FontWeight.SemiBold),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NextTheme(content: @Composable () -> Unit) {
    val colors = remember { lqMiuixColors() }
    val textStyles = remember { lqMiuixTextStyles() }
    MiuixTheme(colors = colors, textStyles = textStyles) {
        // Material3 只作为过渡期的后备主题，页面全面换成 Miuix 组件后可以移除。
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = LqColors.blue,
                onPrimary = Color(0xFF08131F),
                secondary = LqColors.green,
                background = LqColors.bg,
                onBackground = LqColors.text,
                surface = LqColors.surface,
                onSurface = LqColors.text,
                surfaceVariant = LqColors.surfaceHigh,
                onSurfaceVariant = LqColors.muted,
                outline = LqColors.border,
                error = LqColors.red,
            ),
            typography = lingqTypography(),
        ) {
            // Miuix 自带按下反馈，这里只关掉 Material3 的涟漪，避免双层叠加。
            CompositionLocalProvider(LocalRippleConfiguration provides null) {
                content()
            }
        }
    }
}

private fun lingqTypography(): Typography {
    val base = Typography()
    fun style(
        size: Int,
        weight: FontWeight = FontWeight.Normal,
        letterSpacing: Double = 0.0,
    ) = TextStyle(
        fontSize = size.sp,
        lineHeight = (size * 1.28).sp,
        fontWeight = weight,
        letterSpacing = letterSpacing.sp,
    )
    return base.copy(
        displayLarge = style(34, FontWeight.Bold, -0.6),
        headlineLarge = style(28, FontWeight.Bold, -0.4),
        headlineMedium = style(24, FontWeight.Bold, -0.3),
        titleLarge = style(19, FontWeight.SemiBold, -0.2),
        titleMedium = style(16, FontWeight.SemiBold),
        bodyLarge = style(15),
        bodyMedium = style(14),
        bodySmall = style(12),
        labelLarge = style(14, FontWeight.SemiBold),
        labelMedium = style(12, FontWeight.Medium),
        labelSmall = style(10, FontWeight.Medium, 0.4),
    )
}
