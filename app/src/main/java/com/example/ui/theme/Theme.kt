package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Accountix Design System Tokens: ShapeTokens, SpacingTokens, MotionTokens, SemanticFinanceColors,
 * and Performance Visual Profile (§18.2 - §18.6, §18.12.3, §23.1 - §23.3).
 */
enum class ThemeMode(val labelFa: String) {
    LIGHT("روشن"),
    DARK("تاریک"),
    SYSTEM("سیستم")
}

enum class VisualPerformanceProfile(val labelFa: String, val descFa: String) {
    HIGH("کیفیت بالا (High)", "گلس‌مورفیسم کامل، سایه‌های نرم و انیمیشن‌های پیوسته"),
    BALANCED("متوازن (Balanced — پیش‌فرض)", "ظاهر ممتاز با مصرف بهینه باتری و فریم‌ریت ۶۰fps"),
    LOW_END("بهینه برای دستگاه ضعیف (Low-end)", "جایگزینی شیشه با tint ثابت و حذف افکت‌های چندلایه"),
    REDUCED_MOTION("حرکت کمتر (Reduced Motion)", "حذف انیمیشن‌های غیرضروری برای سرعت و دسترس‌پذیری حداکثری")
}

object SpacingTokens {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val xxxl: Dp = 32.dp
    val screenHorizontalPadding: Dp = 20.dp
    val minTouchTarget: Dp = 48.dp
    val primaryButtonHeight: Dp = 54.dp
}

object ShapeTokens {
    val heroCard = RoundedCornerShape(24.dp)
    val card = RoundedCornerShape(20.dp)
    val panel = RoundedCornerShape(16.dp)
    val input = RoundedCornerShape(14.dp)
    val bottomSheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val pill = RoundedCornerShape(999.dp)
}

object MotionTokens {
    const val PressedMs = 110
    const val MicroTransitionMs = 150
    const val ScreenTransitionMs = 200
    const val SheetTransitionMs = 240
    const val ChartRevealMs = 380
}

@Immutable
data class SemanticFinanceColors(
    val isDark: Boolean,
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val accentTeal: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val glassSurfaceTint: Color,
    val glassBorder: Color,
    val surfaceElevated: Color
)

val LocalFinanceColors = staticCompositionLocalOf {
    SemanticFinanceColors(
        isDark = false,
        income = AccountixColors.LightIncome,
        incomeContainer = AccountixColors.LightIncomeContainer,
        expense = AccountixColors.LightExpense,
        expenseContainer = AccountixColors.LightExpenseContainer,
        warning = AccountixColors.LightWarning,
        warningContainer = AccountixColors.LightWarningContainer,
        accentTeal = AccountixColors.LightAccentTeal,
        heroGradientStart = AccountixColors.LightPrimary,
        heroGradientEnd = AccountixColors.LightPrimaryGradientEnd,
        glassSurfaceTint = Color(0xEBFFFFFF),
        glassBorder = Color(0x245267D8),
        surfaceElevated = AccountixColors.LightSurfaceElevated
    )
}

val LocalVisualProfile = staticCompositionLocalOf { VisualPerformanceProfile.BALANCED }

private val LightColorScheme = lightColorScheme(
    primary = AccountixColors.LightPrimary,
    onPrimary = Color.White,
    primaryContainer = AccountixColors.LightPrimaryContainer,
    onPrimaryContainer = AccountixColors.LightTextPrimary,
    secondary = AccountixColors.LightSecondary,
    onSecondary = Color.White,
    tertiary = AccountixColors.LightAccentTeal,
    background = AccountixColors.LightBackground,
    onBackground = AccountixColors.LightTextPrimary,
    surface = AccountixColors.LightSurface,
    onSurface = AccountixColors.LightTextPrimary,
    surfaceVariant = AccountixColors.LightSurfaceVariant,
    onSurfaceVariant = AccountixColors.LightTextSecondary,
    outline = AccountixColors.LightOutline,
    error = AccountixColors.LightError
)

private val DarkColorScheme = darkColorScheme(
    primary = AccountixColors.DarkPrimary,
    onPrimary = AccountixColors.DarkBackground,
    primaryContainer = AccountixColors.DarkPrimaryContainer,
    onPrimaryContainer = AccountixColors.DarkTextPrimary,
    secondary = AccountixColors.DarkSecondary,
    onSecondary = AccountixColors.DarkBackground,
    tertiary = AccountixColors.DarkAccentTeal,
    background = AccountixColors.DarkBackground,
    onBackground = AccountixColors.DarkTextPrimary,
    surface = AccountixColors.DarkSurface,
    onSurface = AccountixColors.DarkTextPrimary,
    surfaceVariant = AccountixColors.DarkSurfaceVariant,
    onSurfaceVariant = AccountixColors.DarkTextSecondary,
    outline = AccountixColors.DarkOutline,
    error = AccountixColors.DarkError
)

val AccountixShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = ShapeTokens.input,
    medium = ShapeTokens.card,
    large = ShapeTokens.heroCard,
    extraLarge = ShapeTokens.bottomSheetTop
)

@Composable
fun AccountixTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    visualProfile: VisualPerformanceProfile = VisualPerformanceProfile.BALANCED,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme

    val financeColors = if (isDark) {
        SemanticFinanceColors(
            isDark = true,
            income = AccountixColors.DarkIncome,
            incomeContainer = AccountixColors.DarkIncomeContainer,
            expense = AccountixColors.DarkExpense,
            expenseContainer = AccountixColors.DarkExpenseContainer,
            warning = AccountixColors.DarkWarning,
            warningContainer = AccountixColors.DarkWarningContainer,
            accentTeal = AccountixColors.DarkAccentTeal,
            heroGradientStart = Color(0xFF2B387E),
            heroGradientEnd = Color(0xFF19224F),
            glassSurfaceTint = Color(0xE61C2636),
            glassBorder = Color(0x28FFFFFF),
            surfaceElevated = AccountixColors.DarkSurfaceElevated
        )
    } else {
        SemanticFinanceColors(
            isDark = false,
            income = AccountixColors.LightIncome,
            incomeContainer = AccountixColors.LightIncomeContainer,
            expense = AccountixColors.LightExpense,
            expenseContainer = AccountixColors.LightExpenseContainer,
            warning = AccountixColors.LightWarning,
            warningContainer = AccountixColors.LightWarningContainer,
            accentTeal = AccountixColors.LightAccentTeal,
            heroGradientStart = AccountixColors.LightPrimary,
            heroGradientEnd = AccountixColors.LightPrimaryGradientEnd,
            glassSurfaceTint = Color(0xEBFFFFFF),
            glassBorder = Color(0x225267D8),
            surfaceElevated = AccountixColors.LightSurfaceElevated
        )
    }

    // Enforce true RTL layout direction for Persian UI (§10, §18.5)
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalFinanceColors provides financeColors,
        LocalVisualProfile provides visualProfile
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AccountixTypography,
            shapes = AccountixShapes,
            content = content
        )
    }
}
